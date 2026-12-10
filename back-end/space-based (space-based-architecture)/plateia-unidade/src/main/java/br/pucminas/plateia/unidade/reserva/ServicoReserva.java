package br.pucminas.plateia.unidade.reserva;

import br.pucminas.plateia.modelo.ItemReserva;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.modelo.NomesGrade;
import br.pucminas.plateia.modelo.PosicaoFila;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.modelo.TipoIngresso;
import br.pucminas.plateia.unidade.bomba.PublicadorMudancas;
import br.pucminas.plateia.unidade.erro.ErroNegocio;
import br.pucminas.plateia.unidade.erro.Erros;
import br.pucminas.plateia.unidade.fila.ServicoFila;
import br.pucminas.plateia.unidade.grade.AjustarContadorProcessor;
import br.pucminas.plateia.unidade.grade.AjustarCotaCpfProcessor;
import br.pucminas.plateia.unidade.grade.AjustarCotaMeiaProcessor;
import br.pucminas.plateia.unidade.grade.ExpirarReservaProcessor;
import br.pucminas.plateia.unidade.grade.Grade;
import br.pucminas.plateia.unidade.grade.LiberarLugarProcessor;
import br.pucminas.plateia.unidade.grade.ReservarLugarProcessor;
import br.pucminas.plateia.unidade.grade.ResultadoLugar;
import br.pucminas.plateia.unidade.privacidade.CifradorCpf;
import br.pucminas.plateia.unidade.privacidade.Cpf;
import br.pucminas.plateia.unidade.privacidade.HasherCpf;
import br.pucminas.plateia.unidade.privacidade.Identificadores;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * RF05 to RF09. Every contended step is an EntryProcessor on the partition that owns the key: CPF quota, half price
 * quota, then each seat in ascending id order. Whatever was held is given back if a later step fails. The database
 * is never on the way: the pump takes the changes afterwards.
 */
public class ServicoReserva {

    public static final int MAXIMO_POR_RESERVA = 4;
    private static final int SUGESTOES = 2;

    private final Grade grade;
    private final ServicoFila fila;
    private final PublicadorMudancas bomba;
    private final HasherCpf hasher;
    private final CifradorCpf cifrador;
    private final Clock relogio;
    private final Duration duracao;

    public ServicoReserva(Grade grade, ServicoFila fila, PublicadorMudancas bomba, HasherCpf hasher,
                          CifradorCpf cifrador, Clock relogio, Duration duracao) {
        this.grade = grade;
        this.fila = fila;
        this.bomba = bomba;
        this.hasher = hasher;
        this.cifrador = cifrador;
        this.relogio = relogio;
        this.duracao = duracao;
    }

    public record Resultado(Reserva reserva, boolean criada) {
    }

    // ---------------------------------------------------------------- reserving

    public Resultado reservar(PedidoReserva pedido, String chaveIdempotencia, String tokenAdmissao,
                              String dispositivo) {
        if (chaveIdempotencia == null || chaveIdempotencia.isBlank()) {
            throw new ErroNegocio(HttpStatus.BAD_REQUEST, "idempotency-key", "Idempotency-Key obrigatória",
                    "Envie o cabeçalho Idempotency-Key, para que tentar de novo não duplique a reserva.");
        }
        String reservaId = Identificadores.novo("R-", 10);
        String anterior = grade.idempotencia().putIfAbsent(chaveIdempotencia, reservaId);
        if (anterior != null) {
            return repetida(anterior);
        }
        if (!bomba.aceitaNovas()) {
            grade.idempotencia().remove(chaveIdempotencia, reservaId);
            throw Erros.bombaIndisponivel();
        }
        try {
            return new Resultado(reservarComAdmissao(reservaId, pedido, tokenAdmissao, dispositivo), true);
        } catch (RuntimeException e) {
            grade.idempotencia().remove(chaveIdempotencia, reservaId);
            throw e;
        }
    }

    /** Same key, same answer (T10). A request still running on another unit is reported, not duplicated. */
    private Resultado repetida(String reservaId) {
        for (int tentativa = 0; tentativa < 20; tentativa++) {
            Reserva reserva = grade.reservas().get(reservaId);
            if (reserva != null) {
                return new Resultado(reserva, false);
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw Erros.conflito("requisicao-em-andamento", "Requisição em andamento",
                "Uma requisição com a mesma Idempotency-Key ainda está sendo processada.");
    }

    private Reserva reservarComAdmissao(String reservaId, PedidoReserva pedido, String tokenAdmissao,
                                        String dispositivo) {
        PosicaoFila admissao = fila.reivindicar(tokenAdmissao, dispositivo);
        try {
            return reservarItens(reservaId, admissao.showId(), pedido);
        } catch (RuntimeException e) {
            fila.devolver(admissao);
            throw e;
        }
    }

    /** The rules without the waiting room: also what the concurrency tests call. */
    public Reserva reservarItens(String reservaId, String showId, PedidoReserva pedido) {
        Show show = grade.show(showId).orElseThrow(() -> Erros.naoEncontrado("Show " + showId + " não encontrado."));
        Setor setor = grade.setor(pedido.setorId())
                .filter(s -> s.showId().equals(showId))
                .orElseThrow(() -> Erros.pedidoInvalido("O setor " + pedido.setorId() + " não é deste show."));
        List<ItemReserva> itens = validarItens(setor, pedido.itens());

        Compensacoes compensacoes = new Compensacoes();
        try {
            consumirCotasCpf(showId, itens, compensacoes);
            consumirCotaMeia(show, itens, compensacoes);
            List<Lugar> lugares = prenderLugares(reservaId, setor, itens, compensacoes);
            Reserva reserva = criar(reservaId, show, setor, itens);
            publicar(lugares, reserva);
            return reserva;
        } catch (RuntimeException e) {
            compensacoes.desfazerTudo();
            throw e;
        }
    }

    private List<ItemReserva> validarItens(Setor setor, List<PedidoReserva.Item> pedidos) {
        if (pedidos.isEmpty() || pedidos.size() > MAXIMO_POR_RESERVA) {
            throw Erros.pedidoInvalido("Cada reserva tem de 1 a 4 ingressos (RN07).");
        }
        if (setor.numerado()) {
            List<String> lugares = pedidos.stream().map(PedidoReserva.Item::lugarId).toList();
            if (lugares.stream().anyMatch(id -> id == null || id.isBlank())) {
                throw Erros.pedidoInvalido("No setor numerado, cada ingresso indica o lugar.");
            }
            if (new HashSet<>(lugares).size() != lugares.size()) {
                throw Erros.pedidoInvalido("O mesmo lugar aparece duas vezes no pedido.");
            }
        } else if (pedidos.stream().anyMatch(item -> item.lugarId() != null && !item.lugarId().isBlank())) {
            throw Erros.pedidoInvalido("A pista não tem lugar marcado: informe só o tipo e o CPF.");
        }
        return pedidos.stream().map(item -> {
            String cpf = Cpf.normalizar(item.cpf());
            return new ItemReserva(setor.numerado() ? item.lugarId() : null, hasher.hash(cpf),
                    cifrador.cifrar(cpf), item.tipo(), setor.preco(item.tipo()));
        }).toList();
    }

    /** RN09, in ascending hash order so two reservations never wait on each other. */
    private void consumirCotasCpf(String showId, List<ItemReserva> itens, Compensacoes compensacoes) {
        Map<String, Long> porCpf = itens.stream()
                .collect(Collectors.groupingBy(ItemReserva::hashCpf, TreeMap::new, Collectors.counting()));
        porCpf.forEach((hash, quantidade) -> {
            String chave = NomesGrade.chaveCotaCpf(showId, hash);
            int n = quantidade.intValue();
            if (!grade.cotasCpf().executeOnKey(chave, new AjustarCotaCpfProcessor(hash, n))) {
                throw Erros.limiteCpf();
            }
            compensacoes.registrar(() -> grade.cotasCpf().executeOnKey(chave, new AjustarCotaCpfProcessor(hash, -n)));
        });
    }

    /** RN10: the half price quota of the whole show is one key, so it never passes 40%. */
    private void consumirCotaMeia(Show show, List<ItemReserva> itens, Compensacoes compensacoes) {
        int meias = (int) itens.stream().filter(ItemReserva::meia).count();
        if (meias == 0) {
            return;
        }
        if (!grade.cotas().executeOnKey(show.showId(), new AjustarCotaMeiaProcessor(meias))) {
            throw Erros.cotaMeiaEsgotada(show.cotaMeia());
        }
        compensacoes.registrar(() -> grade.cotas().executeOnKey(show.showId(), new AjustarCotaMeiaProcessor(-meias)));
    }

    /** RN08: each seat on its owner partition, in ascending id order; standing tickets only move the counter. */
    private List<Lugar> prenderLugares(String reservaId, Setor setor, List<ItemReserva> itens,
                                       Compensacoes compensacoes) {
        List<Lugar> presos = new ArrayList<>();
        if (setor.numerado()) {
            List<String> ordem = itens.stream().map(ItemReserva::lugarId).sorted().toList();
            for (String lugarId : ordem) {
                ResultadoLugar resultado = grade.lugares().executeOnKey(lugarId,
                        new ReservarLugarProcessor(reservaId, setor.setorId()));
                if (!resultado.existe()) {
                    throw Erros.pedidoInvalido("O lugar " + lugarId + " não existe no setor " + setor.setorId() + ".");
                }
                if (!resultado.sucesso()) {
                    throw Erros.lugarIndisponivel(lugarId, sugestoes(setor, resultado.lugar(), ordem));
                }
                presos.add(resultado.lugar());
                compensacoes.registrar(() -> grade.lugares().executeOnKey(lugarId,
                        new LiberarLugarProcessor(reservaId)));
            }
        }
        int quantidade = itens.size();
        boolean coube = grade.contadores().executeOnKey(setor.setorId(),
                new AjustarContadorProcessor(AjustarContadorProcessor.Operacao.RESERVAR, quantidade)) != null;
        if (!coube && !setor.numerado()) {
            throw Erros.setorEsgotado(setor.setorId());
        }
        if (coube) {
            compensacoes.registrar(() -> grade.contadores().executeOnKey(setor.setorId(),
                    new AjustarContadorProcessor(AjustarContadorProcessor.Operacao.LIBERAR, quantidade)));
        }
        return presos;
    }

    /** RN08: the closest free seats of the same row (ties go to the right), so the loser can try again at once. */
    private List<String> sugestoes(Setor setor, Lugar ocupado, List<String> pedidos) {
        List<String> daFila = setor.lugaresDaFila(ocupado.fila());
        return grade.lugares().getAll(new HashSet<>(daFila)).values().stream()
                .filter(Lugar::disponivel)
                .filter(lugar -> !pedidos.contains(lugar.lugarId()))
                .sorted(Comparator.comparingInt((Lugar lugar) -> Math.abs(lugar.numero() - ocupado.numero()))
                        .thenComparing(Comparator.comparingInt(Lugar::numero).reversed()))
                .limit(SUGESTOES)
                .map(Lugar::lugarId)
                .toList();
    }

    private Reserva criar(String reservaId, Show show, Setor setor, List<ItemReserva> itens) {
        Instant agora = relogio.instant();
        List<TipoIngresso> tipos = itens.stream().map(ItemReserva::tipo).toList();
        CalculadoraPreco.Preco preco = CalculadoraPreco.calcular(setor, tipos, show.taxaConveniencia());
        Reserva reserva = new Reserva(reservaId, show.showId(), setor.setorId(), itens, preco.subtotal(),
                preco.taxa(), preco.total(), agora, agora.plus(duracao), EstadoReserva.ATIVA, null, List.of(), 1);
        grade.reservas().set(reservaId, reserva);
        return reserva;
    }

    private void publicar(List<Lugar> lugares, Reserva reserva) {
        Instant agora = relogio.instant();
        List<Mudanca> mudancas = new ArrayList<>();
        lugares.forEach(lugar -> mudancas.add(Mudanca.de(lugar, agora)));
        mudancas.add(Mudanca.de(reserva, agora));
        bomba.publicar(mudancas);
    }

    // ---------------------------------------------------------------- reading

    public Reserva buscar(String reservaId) {
        Reserva reserva = grade.reservas().get(reservaId);
        if (reserva == null) {
            throw Erros.naoEncontrado("Reserva " + reservaId + " não encontrada.");
        }
        return reserva;
    }

    // ---------------------------------------------------------------- expiring (RN06, section 9.3)

    /** Only the reservations this unit owns: each reservation is expired by exactly one unit. */
    public int expirarVencidasLocais() {
        Instant agora = relogio.instant();
        Map<String, Reserva> locais = grade.reservas().getAll(grade.reservas().localKeySet());
        int expiradas = 0;
        for (Reserva reserva : locais.values()) {
            if (reserva.ativa() && reserva.venceu(agora) && expirar(reserva.reservaId()).isPresent()) {
                expiradas++;
            }
        }
        return expiradas;
    }

    /** ATIVA to EXPIRADA, then seats, counter and quotas go back. Empty if someone else got there first. */
    public Optional<Reserva> expirar(String reservaId) {
        Reserva expirada = grade.reservas().executeOnKey(reservaId, new ExpirarReservaProcessor(relogio.instant()));
        if (expirada == null) {
            return Optional.empty();
        }
        List<Lugar> liberados = devolverEstoque(expirada);
        publicar(liberados, expirada);
        return Optional.of(expirada);
    }

    private List<Lugar> devolverEstoque(Reserva reserva) {
        List<Lugar> liberados = reserva.lugares().stream()
                .filter(Objects::nonNull)
                .sorted()
                .map(lugarId -> grade.lugares().executeOnKey(lugarId, new LiberarLugarProcessor(reserva.reservaId())))
                .filter(ResultadoLugar::sucesso)
                .map(ResultadoLugar::lugar)
                .toList();
        grade.contadores().executeOnKey(reserva.setorId(),
                new AjustarContadorProcessor(AjustarContadorProcessor.Operacao.LIBERAR, reserva.quantidade()));
        reserva.itens().stream()
                .collect(Collectors.groupingBy(ItemReserva::hashCpf, TreeMap::new, Collectors.counting()))
                .forEach((hash, quantidade) -> grade.cotasCpf().executeOnKey(
                        NomesGrade.chaveCotaCpf(reserva.showId(), hash),
                        new AjustarCotaCpfProcessor(hash, -quantidade.intValue())));
        if (reserva.meias() > 0) {
            grade.cotas().executeOnKey(reserva.showId(), new AjustarCotaMeiaProcessor(-reserva.meias()));
        }
        return liberados;
    }
}
