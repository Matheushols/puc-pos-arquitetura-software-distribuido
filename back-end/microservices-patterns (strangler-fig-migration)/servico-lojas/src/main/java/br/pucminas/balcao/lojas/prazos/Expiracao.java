package br.pucminas.balcao.lojas.prazos;

import br.pucminas.balcao.lojas.separacao.FilaDeSeparacao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/** RN06: a ready order waits 3 days. */
@Component
class Expiracao {

    private static final Logger LOG = LoggerFactory.getLogger(Expiracao.class);
    private static final Duration ESPERA = Duration.ofDays(3);

    private final FilaDeSeparacao fila;
    private final Clock relogio;

    Expiracao(FilaDeSeparacao fila, Clock relogio) {
        this.fila = fila;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelay = 60_000)
    void expirar() {
        int expirados = fila.expirarProntasAntesDe(relogio.instant().minus(ESPERA));
        if (expirados > 0) {
            LOG.info("{} pedidos não retirados em 3 dias expiraram.", expirados);
        }
    }
}
