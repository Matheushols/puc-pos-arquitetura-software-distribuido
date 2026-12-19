package br.pucminas.martelo.teste;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.lifecycle.Startables;

import br.pucminas.martelo.MarteloApplication;
import io.micrometer.core.instrument.MeterRegistry;

/** A whole Martelo on its own port. All of them share one PostgreSQL and one Redis, the images of the Compose file. */
public final class InstanciaDeTeste implements AutoCloseable {

    private static final int PORTA_DO_REDIS = 6379;
    private static final PostgreSQLContainer<?> BANCO = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("martelo").withUsername("martelo").withPassword("martelo")
            .withCommand("postgres", "-c", "max_connections=300", "-c", "fsync=off");
    private static final GenericContainer<?> REDIS = novoRedis();
    private static final Map<String, InstanciaDeTeste> PERMANENTES = new ConcurrentHashMap<>();

    private final ConfigurableApplicationContext contexto;

    private InstanciaDeTeste(ConfigurableApplicationContext contexto) {
        this.contexto = contexto;
    }

    /** martelo-1, martelo-2 and martelo-3 stay up for the whole build, without the message limit. */
    public static InstanciaDeTeste permanente(int numero) {
        return PERMANENTES.computeIfAbsent("martelo-" + numero,
                nome -> subir(nome, "martelo.tempo-real.mensagens-por-segundo=100000"));
    }

    public static GenericContainer<?> novoRedis() {
        return new GenericContainer<>("redis:7.4-alpine").withExposedPorts(PORTA_DO_REDIS);
    }

    public static InstanciaDeTeste subir(String nome, String... propriedades) {
        return subirComRedis(REDIS, nome, propriedades);
    }

    public static synchronized InstanciaDeTeste subirComRedis(GenericContainer<?> redis, String nome,
                                                              String... propriedades) {
        Startables.deepStart(BANCO, redis).join();
        List<String> todas = new ArrayList<>(List.of(
                "server.port=0",
                "martelo.instancia.nome=" + nome,
                "spring.jmx.enabled=false",
                "spring.main.banner-mode=off",
                "spring.datasource.url=" + BANCO.getJdbcUrl(),
                "spring.datasource.username=martelo",
                "spring.datasource.password=martelo",
                "spring.data.redis.host=" + redis.getHost(),
                "spring.data.redis.port=" + redis.getMappedPort(PORTA_DO_REDIS),
                "martelo.tempo-real.saida=0s"));
        todas.addAll(List.of(propriedades));
        // as arguments: they win over application.yml
        String[] argumentos = todas.stream().map(propriedade -> "--" + propriedade).toArray(String[]::new);
        return new InstanciaDeTeste(new SpringApplicationBuilder(MarteloApplication.class, ConfiguracaoDeTeste.class)
                .registerShutdownHook(false).run(argumentos));
    }

    public <T> T bean(Class<T> tipo) {
        return contexto.getBean(tipo);
    }

    public int porta() {
        return Integer.parseInt(contexto.getEnvironment().getRequiredProperty("local.server.port"));
    }

    public JdbcClient jdbc() {
        return bean(JdbcClient.class);
    }

    public double fechadasCom(int codigo) {
        var contador = bean(MeterRegistry.class).find("martelo.sessoes.fechadas")
                .tag("codigo", Integer.toString(codigo)).counter();
        return contador == null ? 0 : contador.count();
    }

    @Override
    public void close() {
        contexto.close();
    }
}
