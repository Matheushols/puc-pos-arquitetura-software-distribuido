package br.pucminas.plateia.unidade.pagamento;

import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.ItemReserva;
import br.pucminas.plateia.modelo.Json;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.unidade.bomba.PublicadorMudancas;
import br.pucminas.plateia.unidade.erro.Erros;
import br.pucminas.plateia.unidade.grade.AjustarContadorProcessor;
import br.pucminas.plateia.unidade.grade.CompletarVendaProcessor;
import br.pucminas.plateia.unidade.grade.EstornarReservaProcessor;
import br.pucminas.plateia.unidade.grade.Grade;
import br.pucminas.plateia.unidade.grade.PagarReservaProcessor;
import br.pucminas.plateia.unidade.grade.ResultadoLugar;
import br.pucminas.plateia.unidade.grade.VenderLugarProcessor;
import br.pucminas.plateia.unidade.portaria.AssinadorQr;
import br.pucminas.plateia.unidade.privacidade.Hmac;
import br.pucminas.plateia.unidade.privacidade.Identificadores;
import br.pucminas.plateia.unidade.reserva.ServicoReserva;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * RF07 and RF08. A confirmed sale is the one change that goes to the pump synchronously: the webhook only gets 200
 * after Kafka acknowledged it (section 10.4). If the unit falls before that, the provider sends the webhook again,
 * and the idPagamento makes the second delivery harmless (T09).
 */
public class ServicoPagamento {

    private static final long UMA_HORA = 1;

    private final Grade grade;
    private final ServicoReserva reservas;
    private final PublicadorMudancas bomba;
    private final AssinadorQr assinador;
    private final Hmac assinaturaProvedor;
    private final Clock relogio;

    public ServicoPagamento(Grade grade, ServicoReserva reservas, PublicadorMudancas bomba, AssinadorQr assinador,
                            String segredoWebhook, Clock relogio) {
        this.grade = grade;
        this.reservas = reservas;
        this.bomba = bomba;
        this.assinador = assinador;
        this.assinaturaProvedor = new Hmac(segredoWebhook);
        this.relogio = relogio;
    }

    // ---------------------------------------------------------------- starting a payment

    public RespostaPagamento iniciar(String reservaId) {
        Reserva reserva = reservas.buscar(reservaId);
        if (reserva.estado() == EstadoReserva.PAGA) {
            throw Erros.conflito("reserva-paga", "Reserva já paga", "A reserva " + reservaId + " já foi paga.");
        }
        if (!reserva.ativa() || reserva.venceu(relogio.instant())) {
            throw Erros.reservaExpirada(reservaId);
        }
        String idPagamento = Identificadores.novo("PAG-", 12);
        grade.pagamentos().set(idPagamento, reservaId, UMA_HORA, TimeUnit.HOURS);
        return new RespostaPagamento(idPagamento, reservaId, reserva.total(), RespostaPagamento.Resultado.PENDENTE,
                null, "Pagamento enviado ao provedor. A confirmação chega pelo webhook.");
    }

    // ---------------------------------------------------------------- the provider's webhook

    /** Section 17: only the provider knows the secret that signs the body. */
    public RespostaPagamento receber(String corpo, String assinatura) {
        if (assinatura == null || !assinaturaConfere(corpo, assinatura)) {
            throw Erros.naoAutorizado("Assinatura do provedor de pagamento ausente ou inválida.");
        }
        NotificacaoPagamento notificacao = ler(corpo);
        verificarPagamentoConhecido(notificacao);
        return switch (notificacao.status()) {
            case CONFIRMADO -> confirmar(notificacao.reservaId(), notificacao.idPagamento());
            case RECUSADO -> new RespostaPagamento(notificacao.idPagamento(), notificacao.reservaId(), null,
                    RespostaPagamento.Resultado.RECUSADO, null, "Pagamento recusado. A reserva segue até o prazo.");
        };
    }

    private boolean assinaturaConfere(String corpo, String assinatura) {
        try {
            String hex = assinatura.startsWith("sha256=") ? assinatura.substring(7) : assinatura;
            return assinaturaProvedor.confere(corpo, HexFormat.of().parseHex(hex));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static NotificacaoPagamento ler(String corpo) {
        try {
            NotificacaoPagamento notificacao = Json.MAPPER.readValue(corpo, NotificacaoPagamento.class);
            if (notificacao.idPagamento() == null || notificacao.reservaId() == null || notificacao.status() == null) {
                throw Erros.pedidoInvalido("Notificação sem idPagamento, reservaId ou status.");
            }
            return notificacao;
        } catch (JsonProcessingException e) {
            throw Erros.pedidoInvalido("Notificação de pagamento ilegível.");
        }
    }

    /** Section 17: the idPagamento must be one this platform started for this reservation. */
    private void verificarPagamentoConhecido(NotificacaoPagamento notificacao) {
        String reservaDoPagamento = grade.pagamentos().get(notificacao.idPagamento());
        if (reservaDoPagamento != null) {
            if (!reservaDoPagamento.equals(notificacao.reservaId())) {
                throw Erros.pedidoInvalido("O pagamento não pertence a esta reserva.");
            }
            return;
        }
        Reserva reserva = reservas.buscar(notificacao.reservaId());
        if (!notificacao.idPagamento().equals(reserva.idPagamento())) {
            throw Erros.pedidoInvalido("Pagamento desconhecido.");
        }
    }

    /** RN12 and T08/T09: decided by one EntryProcessor on the reservation, serialized with the expiry sweep. */
    public RespostaPagamento confirmar(String reservaId, String idPagamento) {
        PagarReservaProcessor.Resultado resultado = grade.reservas()
                .executeOnKey(reservaId, new PagarReservaProcessor(idPagamento, relogio.instant()));
        return switch (resultado.situacao()) {
            case PAGA_AGORA -> vender(resultado.reserva());
            case JA_PAGA -> resultado.reserva().ingressos().isEmpty()
                    ? vender(resultado.reserva())
                    : republicar(resultado.reserva());
            case PAGA_POR_OUTRO -> estornado(reservaId, idPagamento,
                    "A reserva já foi paga por outro pagamento. Este será estornado.");
            case VENCIDA -> estornar(resultado.reserva(), idPagamento);
            case INEXISTENTE -> throw Erros.naoEncontrado("Reserva " + reservaId + " não encontrada.");
        };
    }

    private RespostaPagamento vender(Reserva paga) {
        Setor setor = grade.setor(paga.setorId()).orElseThrow();
        Instant agora = relogio.instant();
        List<Lugar> lugares = new ArrayList<>();
        List<ItemReserva> itens = setor.numerado()
                ? venderNumerados(paga, lugares)
                : venderPista(paga, setor, lugares);
        if (setor.numerado()) {
            grade.contadores().executeOnKey(setor.setorId(),
                    new AjustarContadorProcessor(AjustarContadorProcessor.Operacao.VENDER, paga.quantidade()));
        }
        List<Ingresso> ingressos = emitir(paga, itens);
        Reserva vendida = grade.reservas().executeOnKey(paga.reservaId(),
                new CompletarVendaProcessor(itens, ingressos.stream().map(Ingresso::codigo).toList()));

        List<Mudanca> mudancas = new ArrayList<>();
        lugares.forEach(lugar -> mudancas.add(Mudanca.de(lugar, agora)));
        ingressos.forEach(ingresso -> mudancas.add(Mudanca.de(ingresso, agora)));
        mudancas.add(Mudanca.de(vendida, agora));
        bomba.publicarAgora(mudancas);
        grade.pagamentos().delete(vendida.idPagamento());
        return vendida(vendida);
    }

    private List<ItemReserva> venderNumerados(Reserva paga, List<Lugar> lugares) {
        for (String lugarId : paga.lugares().stream().sorted().toList()) {
            ResultadoLugar resultado = grade.lugares().executeOnKey(lugarId,
                    new VenderLugarProcessor(paga.reservaId()));
            if (!resultado.sucesso()) {
                throw new IllegalStateException("Lugar " + lugarId + " não está preso pela reserva " + paga.reservaId());
            }
            lugares.add(resultado.lugar());
        }
        return paga.itens();
    }

    /** Standing tickets become numbered seats only now, in sequence (PISTA-000001). */
    private List<ItemReserva> venderPista(Reserva paga, Setor setor, List<Lugar> lugares) {
        int quantidade = paga.quantidade();
        ContadorSetor depois = grade.contadores().executeOnKey(setor.setorId(),
                new AjustarContadorProcessor(AjustarContadorProcessor.Operacao.VENDER, quantidade));
        int primeiro = depois.vendidos() - quantidade + 1;
        List<ItemReserva> itens = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) {
            int numero = primeiro + i;
            String lugarId = setor.idLugarPista(numero);
            Lugar lugar = Lugar.pistaVendido(lugarId, setor.setorId(), numero, paga.reservaId());
            grade.lugares().set(lugarId, lugar);
            lugares.add(lugar);
            itens.add(paga.itens().get(i).comLugar(lugarId));
        }
        return itens;
    }

    private List<Ingresso> emitir(Reserva paga, List<ItemReserva> itens) {
        List<Ingresso> ingressos = new ArrayList<>();
        for (ItemReserva item : itens) {
            String codigo = Identificadores.novo("I-", 14);
            String qr = assinador.assinar(codigo, item.lugarId(), paga.showId(), item.hashCpf());
            Ingresso ingresso = new Ingresso(codigo, paga.reservaId(), paga.showId(), paga.setorId(), item.lugarId(),
                    item.tipo(), item.hashCpf(), item.cpfCifrado(), qr, false, null, 1);
            grade.ingressos().set(codigo, ingresso);
            ingressos.add(ingresso);
        }
        return ingressos;
    }

    /** A webhook delivered again: the sale is sent to the pump again, synchronously, and the writer ignores repeats. */
    private RespostaPagamento republicar(Reserva vendida) {
        Instant agora = relogio.instant();
        List<Mudanca> mudancas = new ArrayList<>();
        grade.lugares().getAll(new HashSet<>(vendida.lugares())).values()
                .forEach(lugar -> mudancas.add(Mudanca.de(lugar, agora)));
        grade.ingressos().getAll(new HashSet<>(vendida.ingressos())).values()
                .forEach(ingresso -> mudancas.add(Mudanca.de(ingresso, agora)));
        mudancas.add(Mudanca.de(vendida, agora));
        bomba.publicarAgora(mudancas);
        return vendida(vendida);
    }

    /** RN12: paid after the deadline. Expires first if the sweep did not run yet, then refunds. */
    private RespostaPagamento estornar(Reserva reserva, String idPagamento) {
        if (reserva.ativa()) {
            reservas.expirar(reserva.reservaId());
        }
        Reserva estornada = grade.reservas().executeOnKey(reserva.reservaId(), new EstornarReservaProcessor(idPagamento));
        if (estornada != null) {
            bomba.publicarAgora(List.of(Mudanca.de(estornada, relogio.instant())));
        }
        grade.pagamentos().delete(idPagamento);
        return estornado(reserva.reservaId(), idPagamento,
                "O pagamento chegou depois do prazo da reserva e será estornado automaticamente.");
    }

    private static RespostaPagamento estornado(String reservaId, String idPagamento, String mensagem) {
        return new RespostaPagamento(idPagamento, reservaId, null, RespostaPagamento.Resultado.ESTORNADA, null,
                mensagem);
    }

    private static RespostaPagamento vendida(Reserva vendida) {
        return new RespostaPagamento(vendida.idPagamento(), vendida.reservaId(), vendida.total(),
                RespostaPagamento.Resultado.VENDIDA, vendida.ingressos(), "Venda concluída. Os ingressos foram emitidos.");
    }

    // ---------------------------------------------------------------- tickets (RF08)

    public List<Ingresso> ingressos(String reservaId) {
        Reserva reserva = reservas.buscar(reservaId);
        if (reserva.estado() != EstadoReserva.PAGA || reserva.ingressos().isEmpty()) {
            throw Erros.conflito("reserva-nao-paga", "Reserva ainda não paga",
                    "Os ingressos são emitidos quando o pagamento é confirmado.");
        }
        var porCodigo = grade.ingressos().getAll(new HashSet<>(reserva.ingressos()));
        return reserva.ingressos().stream().map(porCodigo::get).toList();
    }
}
