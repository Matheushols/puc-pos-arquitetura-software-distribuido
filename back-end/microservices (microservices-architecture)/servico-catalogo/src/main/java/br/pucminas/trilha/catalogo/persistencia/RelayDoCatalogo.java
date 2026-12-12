package br.pucminas.trilha.catalogo.persistencia;

import br.pucminas.trilha.plataforma.outbox.EnvioDeEventos;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * The outbox relay of section 9.3 over MongoDB: publishes each course's events in order, then removes them from the
 * document. A crash in between publishes them again, which the idempotent consumers absorb.
 * The pattern is the chassis', the storage is the team's choice (section 9.3: "o padrão é comum, a biblioteca não").
 */
@Component
@ConditionalOnProperty(name = "trilha.outbox.relay-automatico", havingValue = "true", matchIfMissing = true)
public class RelayDoCatalogo {

    private static final int LOTE = 100;

    private final RepositorioDeCursos repositorio;
    private final EnvioDeEventos envio;

    public RelayDoCatalogo(RepositorioDeCursos repositorio, EnvioDeEventos envio) {
        this.repositorio = repositorio;
        this.envio = envio;
    }

    @Scheduled(fixedDelayString = "${trilha.outbox.intervalo-ms:200}", initialDelay = 1000)
    public void publicarPendentes() {
        for (OutboxDoCurso curso : repositorio.comEventosPendentes(LOTE)) {
            List<UUID> enviados = envio.enviarEmOrdem(curso.outbox().stream().map(EventoNaOutbox::paraEnvio).toList());
            if (!enviados.isEmpty()) {
                repositorio.removerDaOutbox(curso.id(), enviados.stream().map(UUID::toString).toList());
            }
            if (enviados.size() < curso.outbox().size()) {
                return;
            }
        }
    }
}
