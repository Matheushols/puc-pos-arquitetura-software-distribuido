package br.pucminas.garagem.interacoes.manutencao;

import java.time.Clock;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.garagem.interacoes.dominio.Propostas;

/** Expiration of proposals (RN09) and retention of personal data (section 20). */
@Component
class Manutencao {

    private static final Logger LOG = LoggerFactory.getLogger(Manutencao.class);

    private final JdbcClient jdbc;
    private final Propostas propostas;
    private final Clock relogio;

    Manutencao(JdbcClient jdbc, Propostas propostas, Clock relogio) {
        this.jdbc = jdbc;
        this.propostas = propostas;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "PT1M")
    void expirarPropostas() {
        int expiradas = propostas.expirar(relogio.instant());
        if (expiradas > 0) {
            LOG.info("{} propostas expiraram sem resposta", expiradas);
        }
    }

    /** Two years after the ad is closed, what buyers wrote about it is erased. */
    @Scheduled(cron = "0 10 4 * * *")
    @Transactional
    public void apagarDadosAntigos() {
        for (String tabela : List.of("pergunta", "proposta", "favorito", "alerta_preco")) {
            jdbc.sql("DELETE FROM " + tabela + " WHERE anuncio_id IN "
                    + "(SELECT id FROM anuncio_ref WHERE encerrado_em < now() - interval '2 years')").update();
        }
        jdbc.sql("DELETE FROM alerta_preco WHERE alterado_em < now() - interval '30 days'").update();
        // longer than the 30 days the outbox keeps its events
        jdbc.sql("DELETE FROM evento_processado WHERE processado_em < now() - interval '60 days'").update();
    }
}
