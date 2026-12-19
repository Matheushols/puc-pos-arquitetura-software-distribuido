package br.pucminas.martelo.tempo_real.distribuicao;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.martelo.aplicacao.EventoPublicado;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/** Listens only to the auctions that have a client in this instance (section 7.3). */
@Component
class AssinanteRedis implements MessageListener, DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(AssinanteRedis.class);

    private final RedisMessageListenerContainer canais = new RedisMessageListenerContainer();
    // a single thread keeps the order in which Redis delivered
    private final ExecutorService emOrdem = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("pubsub-entrega").factory());
    private final ObjectMapper json;
    private final Timer atraso;
    private volatile Consumer<EventoPublicado> destino = evento -> { };

    AssinanteRedis(RedisConnectionFactory conexoes, ObjectMapper json, MeterRegistry metricas) {
        this.json = json;
        this.atraso = Timer.builder("martelo.pubsub.atraso").description("Da publicação até esta instância")
                .register(metricas);
        canais.setConnectionFactory(conexoes);
        canais.setTaskExecutor(emOrdem);
        canais.setSubscriptionExecutor(new SimpleAsyncTaskExecutor("pubsub-assinatura-"));
        canais.afterPropertiesSet();
        canais.start();
    }

    void entregarA(Consumer<EventoPublicado> novoDestino) {
        this.destino = novoDestino;
    }

    /** False when Redis did not answer: the events keep coming from PostgreSQL, and it is tried again later. */
    boolean assinar(String leilao) {
        try {
            canais.addMessageListener(this, topico(leilao));
            return true;
        } catch (RuntimeException e) {
            LOG.warn("sem assinatura do leilão {}: {}", leilao, e.getMessage());
            return false;
        }
    }

    void cancelar(String leilao) {
        try {
            canais.removeMessageListener(this, topico(leilao));
        } catch (RuntimeException e) {
            LOG.warn("assinatura do leilão {} não cancelada: {}", leilao, e.getMessage());
        }
    }

    @Override
    public void onMessage(Message mensagem, byte[] padrao) {
        try {
            MensagemDistribuida recebida = json.readValue(
                    new String(mensagem.getBody(), StandardCharsets.UTF_8), MensagemDistribuida.class);
            atraso.record(Duration.ofMillis(Math.max(0, System.currentTimeMillis() - recebida.publicadaEm())));
            destino.accept(recebida.evento());
        } catch (JsonProcessingException e) {
            LOG.warn("mensagem ilegível no Redis: {}", e.getMessage());
        }
    }

    private static PatternTopic topico(String leilao) {
        return new PatternTopic(MensagemDistribuida.canaisDoLeilao(leilao));
    }

    @Override
    public void destroy() throws Exception {
        canais.destroy();
        emOrdem.shutdown();
    }
}
