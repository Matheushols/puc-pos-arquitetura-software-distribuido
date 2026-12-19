package br.pucminas.martelo.tempo_real.distribuicao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.martelo.aplicacao.EventoPublicado;
import br.pucminas.martelo.aplicacao.portas.CanalDeEventos;

/** Section 11.3: fast, not reliable. What gets lost here is read from PostgreSQL by {@link EntregaDeEventos}. */
@Component
class PublicadorRedis implements CanalDeEventos {

    private static final Logger LOG = LoggerFactory.getLogger(PublicadorRedis.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    PublicadorRedis(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    @Override
    public void publicar(EventoPublicado evento) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            enviar(evento);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                enviar(evento);
            }
        });
    }

    private void enviar(EventoPublicado evento) {
        try {
            redis.convertAndSend(MensagemDistribuida.canal(evento.leilao(), evento.lote()),
                    json.writeValueAsString(new MensagemDistribuida(evento, System.currentTimeMillis())));
        } catch (DataAccessException e) {
            LOG.warn("evento {} do lote {} não publicado: {}", evento.evento().sequencia(), evento.lote(),
                    e.getMessage());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("evento que não vira JSON", e);
        }
    }
}
