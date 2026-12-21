package br.pucminas.largada.processador;

import br.pucminas.largada.cronometragem.dados.BancoDaCronometragem;
import br.pucminas.largada.cronometragem.dados.BancoDaCronometragem.NovaPassagem;
import br.pucminas.largada.cronometragem.dados.Participante;
import br.pucminas.largada.cronometragem.dados.ProvaCronometrada;
import br.pucminas.largada.plataforma.eventos.Eventos;
import br.pucminas.largada.plataforma.eventos.Mensagem;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * RF07. A batch of readings is one transaction: passages and times are saved together, and the messages are
 * acknowledged only after the commit. A replica that dies in the middle leaves the batch to another one.
 */
@Component
class ProcessadorDeLeituras {

    private static final Logger LOG = LoggerFactory.getLogger(ProcessadorDeLeituras.class);
    private static final int LOTE = 200;

    private final Eventos eventos;
    private final BancoDaCronometragem banco;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final Timer atraso;
    private final Counter orfas;

    ProcessadorDeLeituras(Eventos eventos, BancoDaCronometragem banco, TransactionTemplate transacao, Clock relogio,
                          MeterRegistry metricas) {
        this.eventos = eventos;
        this.banco = banco;
        this.transacao = transacao;
        this.relogio = relogio;
        this.atraso = Timer.builder("largada.leitura.atraso").publishPercentileHistogram()
                .description("Do tapete ao resultado ao vivo (SLO de 30 s)").register(metricas);
        this.orfas = metricas.counter("largada.leituras.orfas");
    }

    @EventListener(ApplicationReadyEvent.class)
    void assinar() {
        eventos.assinarEmLotes(Eventos.FLUXO_LEITURAS, "processador", "leituras.>", LOTE, this::processar);
    }

    void processar(List<Mensagem> mensagens) {
        Map<UUID, List<Leitura>> porProva = mensagens.stream().map(m -> m.dados(Leitura.class))
                .collect(Collectors.groupingBy(Leitura::provaId));
        transacao.executeWithoutResult(estado -> porProva.forEach(this::processarDaProva));
        Instant agora = relogio.instant();
        mensagens.forEach(m -> atraso.record(Duration.between(m.publicadaEm(), agora)));
    }

    private void processarDaProva(UUID provaId, List<Leitura> leituras) {
        Optional<ProvaCronometrada> encontrada = banco.prova(provaId);
        if (encontrada.isEmpty()) {
            // The event of the race may still be on its way to Resultados: try again later.
            throw new IllegalStateException("Prova " + provaId + " ainda desconhecida da cronometragem");
        }
        ProvaCronometrada prova = encontrada.get();
        if (prova.oficializada()) {
            LOG.warn("{} leituras da prova {} chegaram depois da oficializacao e foram ignoradas", leituras.size(), provaId);
            return;
        }
        Map<String, Participante> participantes = banco.travarPorChip(provaId,
                leituras.stream().map(Leitura::chip).collect(Collectors.toSet()));
        List<NovaPassagem> passagens = new ArrayList<>();
        Set<UUID> afetados = new HashSet<>();
        for (Leitura leitura : leituras) {
            Participante participante = participantes.get(leitura.chip());
            if (participante == null) {
                banco.registrarOrfa(provaId, leitura.chip(), leitura.ponto(), leitura.instante(), leitura.tapeteId());
                orfas.increment();
            } else if (!leitura.instante().isBefore(prova.inicio())) {
                passagens.add(new NovaPassagem(participante.inscricaoId(), leitura.ponto(), leitura.instante(), leitura.tapeteId()));
                afetados.add(participante.inscricaoId());
            }
        }
        banco.registrarPassagens(passagens);
        banco.recalcular(prova, afetados);
    }
}
