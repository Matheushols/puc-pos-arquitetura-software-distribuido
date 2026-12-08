package br.pucminas.volta.testes;

import br.pucminas.volta.eventos.Topico;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.util.Map;

/**
 * PostgreSQL for tests, with the image of section 20.1, and the {@link AssinanteDeTeste} that plays every other
 * service. One set per JVM, so each Maven module pays the start-up once.
 */
public final class InfraVolta {

    public static final String SENHA_SERVICOS = "volta-teste";
    private static final String SCRIPT_INICIAL = "01_bancos_e_usuarios.sql";

    private static InfraVolta instancia;

    private final PostgreSQLContainer<?> postgres;
    private final AssinanteDeTeste assinante;

    private InfraVolta(PostgreSQLContainer<?> postgres, AssinanteDeTeste assinante) {
        this.postgres = postgres;
        this.assinante = assinante;
    }

    public static synchronized InfraVolta iniciar() {
        if (instancia == null) {
            PostgreSQLContainer<?> postgres = novoPostgres();
            postgres.start();
            instancia = new InfraVolta(postgres, AssinanteDeTeste.iniciar());
        }
        return instancia;
    }

    /** Points a Spring test at the database of one service; every topic it publishes goes to the test subscriber. */
    public void registrar(DynamicPropertyRegistry registro, String banco, String usuario) {
        propriedades(banco, usuario).forEach((nome, valor) -> registro.add(nome, () -> valor));
        for (Topico topico : Topico.values()) {
            registro.add("volta.assinantes." + topico.nome() + "[0]", assinante::url);
        }
    }

    public Map<String, String> propriedades(String banco, String usuario) {
        return Map.of(
                "spring.datasource.url", urlDoBanco(banco),
                "spring.datasource.username", usuario,
                "spring.datasource.password", SENHA_SERVICOS);
    }

    public String urlDoBanco(String banco) {
        return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + banco;
    }

    AssinanteDeTeste assinante() {
        return assinante;
    }

    private static PostgreSQLContainer<?> novoPostgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName("volta_admin")
                .withUsername("volta_admin")
                .withPassword("volta_admin")
                .withEnv("VOLTA_DB_PASSWORD", SENHA_SERVICOS)
                .withCopyFileToContainer(MountableFile.forClasspathResource("volta-testes/db/init/" + SCRIPT_INICIAL),
                        "/docker-entrypoint-initdb.d/" + SCRIPT_INICIAL);
    }
}
