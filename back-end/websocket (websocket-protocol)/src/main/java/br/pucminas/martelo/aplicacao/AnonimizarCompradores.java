package br.pucminas.martelo.aplicacao;

import java.time.Clock;
import java.time.Period;
import java.time.ZoneOffset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Leiloes;

/** LGPD (section 18): after the retention period the bids stay, but nobody can tell whose they were. */
@Component
public class AnonimizarCompradores {

    private static final Logger LOG = LoggerFactory.getLogger(AnonimizarCompradores.class);

    private final Leiloes leiloes;
    private final Clock relogio;
    private final Period guarda;

    AnonimizarCompradores(Leiloes leiloes, Clock relogio, @Value("${martelo.guarda:P5Y}") Period guarda) {
        this.leiloes = leiloes;
        this.relogio = relogio;
        this.guarda = guarda;
    }

    @Scheduled(cron = "${martelo.anonimizacao:0 30 3 * * *}", zone = "America/Sao_Paulo")
    @Transactional
    public void executar() {
        int compradores = leiloes.anonimizarAntesDe(
                relogio.instant().atZone(ZoneOffset.UTC).minus(guarda).toInstant());
        if (compradores > 0) {
            LOG.info("{} compradores anonimizados", compradores);
        }
    }
}
