package br.pucminas.garagem.interacoes.eventos;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Reads the Redis Stream as a consumer group. An event is confirmed only after the database commits, so a restart
 * resumes from what was not confirmed (T20) and nothing is lost in between.
 */
@Component
@EnableConfigurationProperties(PropriedadesEventos.class)
@ConditionalOnProperty("garagem.eventos.ativo")
class ConsumidorPrecos implements SmartLifecycle {

    static final String STREAM = "garagem:precos";
    static final String GRUPO = "interacoes";

    private static final Logger LOG = LoggerFactory.getLogger(ConsumidorPrecos.class);
    private static final int LOTE = 50;
    private static final long PAUSA_DEPOIS_DE_FALHA_MS = 1_000;
    private static final long PRAZO_PARA_PARAR_MS = 5_000;

    private final StringRedisTemplate redis;
    private final ProcessadorDeEventos processador;
    private final Entregas entregas;
    private final PropriedadesEventos propriedades;
    private volatile Thread leitor;

    ConsumidorPrecos(StringRedisTemplate redis, ProcessadorDeEventos processador, Entregas entregas,
            PropriedadesEventos propriedades) {
        this.redis = redis;
        this.processador = processador;
        this.entregas = entregas;
        this.propriedades = propriedades;
    }

    @Override
    public void start() {
        leitor = Thread.ofPlatform().name("consumidor-precos").start(this::consumir);
    }

    @Override
    public void stop() {
        Thread atual = leitor;
        leitor = null;
        if (atual == null) {
            return;
        }
        atual.interrupt();
        try {
            atual.join(PRAZO_PARA_PARAR_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return leitor != null;
    }

    private void consumir() {
        while (isRunning()) {
            try {
                criarGrupo();
                retomarNaoConfirmados();
                while (isRunning()) {
                    processar(ler(ReadOffset.lastConsumed()));
                }
            } catch (RuntimeException e) {
                if (isRunning()) {
                    LOG.warn("stream {}: nova tentativa em instantes ({})", STREAM, e.getMessage());
                    pausar();
                }
            }
        }
    }

    /** From the beginning of the stream, so a new consumer also learns about the ads that already exist. */
    private void criarGrupo() {
        try {
            redis.opsForStream().createGroup(STREAM, ReadOffset.from("0"), GRUPO);
        } catch (RuntimeException e) {
            if (!contem(e, "BUSYGROUP")) {
                throw e;
            }
        }
    }

    private void retomarNaoConfirmados() {
        List<MapRecord<String, Object, Object>> pendentes = ler(ReadOffset.from("0"));
        while (!pendentes.isEmpty()) {
            LOG.info("stream {}: retomando {} eventos não confirmados", STREAM, pendentes.size());
            processar(pendentes);
            pendentes = ler(ReadOffset.from("0"));
        }
    }

    private List<MapRecord<String, Object, Object>> ler(ReadOffset posicao) {
        List<MapRecord<String, Object, Object>> registros = redis.opsForStream().read(
                Consumer.from(GRUPO, propriedades.consumidor()),
                StreamReadOptions.empty().count(LOTE).block(propriedades.espera()),
                StreamOffset.create(STREAM, posicao));
        return registros == null ? List.of() : registros;
    }

    private void processar(List<MapRecord<String, Object, Object>> registros) {
        for (MapRecord<String, Object, Object> registro : registros) {
            try {
                entregas.precos(processador.processar(textos(registro)));
            } catch (IllegalArgumentException | NullPointerException e) {
                // a malformed event would block the stream forever: it is logged and skipped
                LOG.error("stream {}: evento {} descartado", STREAM, registro.getId(), e);
            }
            redis.opsForStream().acknowledge(GRUPO, registro);
        }
    }

    private static Map<String, String> textos(MapRecord<String, Object, Object> registro) {
        return registro.getValue().entrySet().stream()
                .collect(Collectors.toMap(campo -> campo.getKey().toString(), campo -> campo.getValue().toString()));
    }

    private static boolean contem(Throwable erro, String texto) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains(texto)) {
                return true;
            }
        }
        return false;
    }

    private static void pausar() {
        try {
            Thread.sleep(PAUSA_DEPOIS_DE_FALHA_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
