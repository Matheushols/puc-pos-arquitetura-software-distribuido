package br.pucminas.largada.inscricoes.aplicacao;

import br.pucminas.largada.inscricoes.dados.ListaDeEspera;
import br.pucminas.largada.inscricoes.dados.Provas;
import br.pucminas.largada.inscricoes.dados.RepositorioDeInscricoes;
import br.pucminas.largada.inscricoes.dominio.Inscricao;
import br.pucminas.largada.inscricoes.dominio.ProvaAberta;
import br.pucminas.largada.inscricoes.dominio.StatusEspera;
import br.pucminas.largada.inscricoes.dominio.StatusInscricao;
import br.pucminas.largada.plataforma.erros.Problema;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.MultiGauge;
import io.micrometer.core.instrument.Tags;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The clocks of RN01 and RN04. Every replica runs them; SKIP LOCKED gives each one different rows, so there is no
 * leader to elect and a replica that dies takes nothing with it.
 */
@Component
class Rotinas {

    private static final int LOTE = 200;
    /** Gives the request that created the entry time to create the charge itself. */
    private static final Duration ESPERA_ANTES_DE_RETOMAR = Duration.ofSeconds(10);

    private final Inscricoes inscricoes;
    private final RepositorioDeInscricoes repositorio;
    private final ListaDeEspera espera;
    private final Provas provas;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final MultiGauge vagasRestantes;

    Rotinas(Inscricoes inscricoes, RepositorioDeInscricoes repositorio, ListaDeEspera espera, Provas provas,
            TransactionTemplate transacao, Clock relogio, MeterRegistry metricas) {
        this.inscricoes = inscricoes;
        this.repositorio = repositorio;
        this.espera = espera;
        this.provas = provas;
        this.transacao = transacao;
        this.relogio = relogio;
        this.vagasRestantes = MultiGauge.builder("largada.vagas.restantes").register(metricas);
    }

    /** RN01: 15 minutes without payment, and the place goes back. */
    @Scheduled(fixedDelay = 5_000, initialDelay = 5_000)
    void expirarReservas() {
        Integer expiradas;
        do {
            expiradas = transacao.execute(estado -> {
                Instant agora = relogio.instant();
                List<RepositorioDeInscricoes.Vencida> vencidas = repositorio.travarVencidas(agora, LOTE);
                for (RepositorioDeInscricoes.Vencida vencida : vencidas) {
                    repositorio.mudarStatus(vencida.id(), StatusInscricao.EXPIRADA);
                    inscricoes.liberarVaga(vencida.provaId(), agora);
                }
                return vencidas.size();
            });
        } while (expiradas != null && expiradas == LOTE);
    }

    /** RN04: 2 hours without an answer, and the place goes to the next one. */
    @Scheduled(fixedDelay = 15_000, initialDelay = 5_000)
    void encerrarOfertasVencidas() {
        transacao.executeWithoutResult(estado -> {
            Instant agora = relogio.instant();
            for (ListaDeEspera.OfertaVencida vencida : espera.travarOfertasVencidas(agora, LOTE)) {
                espera.mudarStatus(vencida.id(), StatusEspera.ENCERRADA);
                inscricoes.liberarVaga(vencida.provaId(), agora);
            }
        });
    }

    /** Closes the gap between a place given back to the counter and a newcomer who went to the waiting list. */
    @Scheduled(fixedDelay = 15_000, initialDelay = 10_000)
    void ofertarVagasLivres() {
        for (UUID provaId : provas.comVagaEEspera()) {
            boolean ofertou;
            do {
                ofertou = Boolean.TRUE.equals(transacao.execute(estado -> {
                    if (provas.reservarVagaParaEspera(provaId).isEmpty()) {
                        return false;
                    }
                    if (espera.ofertarAoPrimeiro(provaId, relogio.instant().plus(ProvaAberta.PRAZO_DA_OFERTA)).isEmpty()) {
                        estado.setRollbackOnly();
                        return false;
                    }
                    return true;
                }));
            } while (ofertou);
        }
    }

    /** Section 19: the charges that the gateway could not create, once it is back. */
    @Scheduled(fixedDelay = 15_000, initialDelay = 15_000)
    void retomarCobrancas() {
        for (Inscricao inscricao : repositorio.semCobranca(relogio.instant().minus(ESPERA_ANTES_DE_RETOMAR), LOTE)) {
            try {
                inscricoes.cobrar(inscricao);
            } catch (Problema pagamentoAindaFora) {
                return;
            }
        }
    }

    @Scheduled(fixedDelay = 15_000)
    void medirVagas() {
        vagasRestantes.register(provas.ocupacao(relogio.instant()).stream()
                .map(p -> MultiGauge.Row.of(Tags.of("prova", p.nome()), p.vagas() - p.vendidas())).toList(), true);
    }
}
