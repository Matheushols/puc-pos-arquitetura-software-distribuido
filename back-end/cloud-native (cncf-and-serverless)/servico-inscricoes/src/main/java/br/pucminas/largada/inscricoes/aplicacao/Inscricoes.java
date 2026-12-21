package br.pucminas.largada.inscricoes.aplicacao;

import br.pucminas.largada.inscricoes.dados.ListaDeEspera;
import br.pucminas.largada.inscricoes.dados.Provas;
import br.pucminas.largada.inscricoes.dados.RepositorioDeInscricoes;
import br.pucminas.largada.inscricoes.dominio.Inscricao;
import br.pucminas.largada.inscricoes.dominio.InscricaoRecusadaException;
import br.pucminas.largada.inscricoes.dominio.Lote;
import br.pucminas.largada.inscricoes.dominio.Meio;
import br.pucminas.largada.inscricoes.dominio.ProvaAberta;
import br.pucminas.largada.inscricoes.dominio.StatusEspera;
import br.pucminas.largada.inscricoes.dominio.StatusInscricao;
import br.pucminas.largada.inscricoes.eventos.Saida;
import br.pucminas.largada.inscricoes.pagamentos.ClienteDePagamentos;
import br.pucminas.largada.inscricoes.pagamentos.PagamentosIndisponiveisException;
import br.pucminas.largada.plataforma.dados.ProtecaoDeDados;
import br.pucminas.largada.plataforma.erros.Problema;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** RF02, RF04 and RF05: places, the waiting list, numbers and chips. */
@Service
public class Inscricoes {

    private static final Logger LOG = LoggerFactory.getLogger(Inscricoes.class);
    private static final int ESPERA_SUGERIDA_EM_SEGUNDOS = 30;

    private final Provas provas;
    private final RepositorioDeInscricoes inscricoes;
    private final ListaDeEspera espera;
    private final ClienteDePagamentos pagamentos;
    private final Saida saida;
    private final ProtecaoDeDados protecao;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final MeterRegistry metricas;

    Inscricoes(Provas provas, RepositorioDeInscricoes inscricoes, ListaDeEspera espera, ClienteDePagamentos pagamentos,
               Saida saida, ProtecaoDeDados protecao, TransactionTemplate transacao, Clock relogio, MeterRegistry metricas) {
        this.provas = provas;
        this.inscricoes = inscricoes;
        this.espera = espera;
        this.pagamentos = pagamentos;
        this.saida = saida;
        this.protecao = protecao;
        this.transacao = transacao;
        this.relogio = relogio;
        this.metricas = metricas;
    }

    public record Pedido(UUID provaId, String cpf, String nome, String categoria, Meio meio, boolean nomePublico) {
    }

    public sealed interface Inicio permits Reservada, NaEspera {
    }

    public record Reservada(Inscricao inscricao) implements Inicio {
    }

    public record NaEspera(UUID esperaId, long posicao) implements Inicio {
    }

    public Inicio iniciar(Pedido pedido) {
        Instant agora = relogio.instant();
        ProvaAberta prova = prova(pedido.provaId());
        prova.exigirAberta(agora);
        prova.exigirCategoria(pedido.categoria());
        String cpf = protecao.hashDoCpf(pedido.cpf());
        if (inscricoes.temAtiva(prova.id(), cpf) || espera.temAtivo(prova.id(), cpf)) {
            throw cpfRepetido();
        }
        String nome = protecao.cifrar(pedido.nome());
        Inicio inicio;
        try {
            inicio = transacao.execute(estado -> reservarOuEsperar(prova, pedido, cpf, nome, agora));
        } catch (DuplicateKeyException mesmoCpfAoMesmoTempo) {
            throw cpfRepetido();
        }
        contar(inicio instanceof Reservada ? "reservada" : "espera");
        return inicio instanceof Reservada reservada ? new Reservada(cobrar(reservada.inscricao())) : inicio;
    }

    /** Few statements while the row of the race is locked: the counter is the hot spot of the opening. */
    private Inicio reservarOuEsperar(ProvaAberta prova, Pedido pedido, String cpf, String nome, Instant agora) {
        OptionalInt vendidas = provas.reservarVaga(prova.id());
        if (vendidas.isEmpty()) {
            UUID lugar = espera.entrar(prova.id(), cpf, nome, pedido.nomePublico(), pedido.categoria(), pedido.meio(), agora);
            return new NaEspera(lugar, espera.posicao(lugar));
        }
        Lote lote = prova.loteAtual(agora, vendidas.getAsInt() - 1);
        Inscricao nova = Inscricao.reservada(prova.id(), cpf, nome, pedido.nomePublico(), pedido.categoria(),
                lote.preco(), pedido.meio(), null, agora);
        inscricoes.inserir(nova);
        return new Reservada(nova);
    }

    /**
     * Outside the transaction, so a slow gateway never holds the row of the race. When it fails, the place stays
     * held without the clock running, and a routine tries again (section 19).
     */
    public Inscricao cobrar(Inscricao inscricao) {
        try {
            ClienteDePagamentos.Cobranca cobranca = pagamentos.cobrar(inscricao.id(), inscricao.preco(), inscricao.meio());
            inscricoes.iniciarPrazo(inscricao.id(), inscricao.prazoDePagamento(relogio.instant()), cobranca.qrCode());
        } catch (PagamentosIndisponiveisException erro) {
            LOG.warn("Cobranca da inscricao {} adiada: {}", inscricao.id(), erro.getMessage());
            throw new Problema(HttpStatus.SERVICE_UNAVAILABLE, "pagamento-indisponivel",
                    "Vaga reservada, mas o pagamento está fora do ar. O prazo de 15 minutos só começa quando a cobrança for criada.")
                    .com("inscricaoId", inscricao.id()).com("retryAfter", ESPERA_SUGERIDA_EM_SEGUNDOS);
        }
        return inscricoes.buscar(inscricao.id()).orElseThrow();
    }

    public Inscricao cobrarDeNovo(UUID id) {
        Inscricao inscricao = buscar(id);
        if (inscricao.status() != StatusInscricao.RESERVADA) {
            throw new InscricaoRecusadaException("sem-cobranca-pendente", "Esta inscrição não espera pagamento.");
        }
        return cobrar(inscricao);
    }

    /** RN04: the offer becomes an entry with what is left of the 2 hours. */
    public Inscricao aceitarOferta(UUID esperaId) {
        Instant agora = relogio.instant();
        Inscricao nova = transacao.execute(estado -> {
            ListaDeEspera.Lugar lugar = espera.travar(esperaId)
                    .orElseThrow(() -> Problema.naoEncontrado("Lugar na lista de espera não encontrado."));
            if (lugar.status() != StatusEspera.OFERTADA) {
                throw new InscricaoRecusadaException("sem-oferta", "Não há vaga oferecida para este lugar da lista.");
            }
            if (lugar.ofertaAte().isBefore(agora)) {
                throw new InscricaoRecusadaException("oferta-vencida", "O prazo de 2 horas da oferta terminou.");
            }
            ProvaAberta prova = prova(lugar.provaId());
            Lote lote = prova.loteAtual(agora, provas.vendidas(prova.id()) - 1);
            Inscricao inscricao = Inscricao.reservada(prova.id(), lugar.cpfHash(), lugar.nomeCifrado(),
                    lugar.nomePublico(), lugar.categoria(), lote.preco(), lugar.meio(), lugar.ofertaAte(), agora);
            inscricoes.inserir(inscricao);
            espera.mudarStatus(esperaId, StatusEspera.ACEITA);
            return inscricao;
        });
        return cobrar(nova);
    }

    public record PagamentoConfirmado(UUID inscricaoId, String idExterno) {
    }

    /**
     * RN05, when the payment arrives. A late payment still gets the place if there is one; otherwise it is refunded.
     * The event is repeated when something fails, so every path is safe to run twice.
     */
    public void confirmarPagamento(PagamentoConfirmado pagamento) {
        transacao.executeWithoutResult(estado -> {
            Optional<Inscricao> encontrada = inscricoes.travar(pagamento.inscricaoId());
            if (encontrada.isEmpty()) {
                LOG.warn("Pagamento {} de inscricao desconhecida", pagamento.idExterno());
                return;
            }
            Inscricao inscricao = encontrada.get();
            switch (inscricao.status()) {
                case CONFIRMADA -> LOG.debug("Pagamento repetido da inscricao {}", inscricao.id());
                case RESERVADA -> confirmar(inscricao);
                case EXPIRADA, CANCELADA -> confirmarAtrasado(inscricao);
            }
        });
    }

    private void confirmarAtrasado(Inscricao inscricao) {
        boolean semOutraAtiva = !inscricoes.temAtiva(inscricao.provaId(), inscricao.cpfHash());
        if (semOutraAtiva && provas.reservarVaga(inscricao.provaId()).isPresent()) {
            confirmar(inscricao);
            return;
        }
        LOG.info("Pagamento atrasado da inscricao {} sem vaga: estorno", inscricao.id());
        pedirEstorno(inscricao.id(), "pagamento depois do prazo, sem vaga");
    }

    private void confirmar(Inscricao inscricao) {
        int numero = provas.proximoNumero(inscricao.provaId(), inscricao.categoria());
        String chip = Inscricao.chip(inscricao.provaId(), numero);
        inscricoes.confirmar(inscricao.id(), numero, chip, relogio.instant());
        saida.registrar("eventos.inscricao.confirmada", "inscricao-confirmada-" + inscricao.id(), Map.of(
                "inscricaoId", inscricao.id(), "provaId", inscricao.provaId(), "numeroPeito", numero, "chip", chip,
                "categoria", inscricao.categoria(), "nomeCifrado", inscricao.nomeCifrado(),
                "nomePublico", inscricao.nomePublico()));
        contar("confirmada");
    }

    /** Section 17.1: a confirmed entry may be given up within the deadline of the rules, with a refund. */
    public void cancelar(UUID id) {
        Instant agora = relogio.instant();
        transacao.executeWithoutResult(estado -> {
            Inscricao inscricao = inscricoes.travar(id).orElseThrow(() -> Problema.naoEncontrado("Inscrição não encontrada."));
            switch (inscricao.status()) {
                case CONFIRMADA -> {
                    prova(inscricao.provaId()).exigirPrazoDeCancelamento(agora);
                    provas.devolverNumero(inscricao.provaId(), inscricao.categoria(), inscricao.numeroPeito());
                    saida.registrar("eventos.inscricao.cancelada", "inscricao-cancelada-" + id,
                            Map.of("inscricaoId", id, "provaId", inscricao.provaId()));
                    pedirEstorno(id, "desistencia");
                }
                case RESERVADA -> LOG.info("Reserva {} desfeita pelo corredor", id);
                case EXPIRADA, CANCELADA -> throw new InscricaoRecusadaException("inscricao-encerrada", "A inscrição já foi encerrada.");
            }
            inscricoes.mudarStatus(id, StatusInscricao.CANCELADA);
            liberarVaga(inscricao.provaId(), agora);
        });
    }

    private void pedirEstorno(UUID inscricaoId, String motivo) {
        saida.registrar("eventos.inscricao.estorno-solicitado", "estorno-solicitado-" + inscricaoId,
                Map.of("inscricaoId", inscricaoId, "motivo", motivo));
    }

    /** RN01 and RN04: a place given back goes to the first of the waiting list, or back to the counter. */
    void liberarVaga(UUID provaId, Instant agora) {
        Optional<UUID> ofertada = espera.ofertarAoPrimeiro(provaId, agora.plus(ProvaAberta.PRAZO_DA_OFERTA));
        if (ofertada.isPresent()) {
            LOG.info("Vaga da prova {} oferecida ao lugar {} da lista de espera", provaId, ofertada.get());
        } else {
            provas.devolverVaga(provaId);
        }
    }

    public Inscricao buscar(UUID id) {
        return inscricoes.buscar(id).orElseThrow(() -> Problema.naoEncontrado("Inscrição não encontrada."));
    }

    public ListaDeEspera.Lugar lugar(UUID id) {
        return espera.buscar(id).orElseThrow(() -> Problema.naoEncontrado("Lugar na lista de espera não encontrado."));
    }

    public long posicao(UUID esperaId) {
        return espera.posicao(esperaId);
    }

    public String nome(String cifrado) {
        return protecao.decifrar(cifrado);
    }

    private ProvaAberta prova(UUID id) {
        return provas.buscar(id).orElseThrow(() -> Problema.naoEncontrado("Prova não encontrada ou ainda não publicada."));
    }

    private static InscricaoRecusadaException cpfRepetido() {
        return new InscricaoRecusadaException("cpf-ja-inscrito", "Este CPF já tem inscrição ou lugar na lista de espera desta prova.");
    }

    private void contar(String resultado) {
        metricas.counter("largada.inscricoes", "resultado", resultado).increment();
    }
}
