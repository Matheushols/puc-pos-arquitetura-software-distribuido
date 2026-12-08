package br.pucminas.pulso.banco;

import org.flywaydb.core.Flyway;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * The shared database for tests: PostgreSQL 16 in a container, created by the same init scripts
 * Docker Compose uses, with every service's migrations applied by that service's own user, in deploy order.
 * One container per JVM, so each Maven module pays the start-up once.
 */
public final class BancoPulso {

    private static final String BANCO = "pulso";
    private static final List<String> SCRIPTS_INICIAIS = List.of(
            "01_esquemas.sql", "02_usuarios_e_permissoes.sql", "03_comum.sql");

    private static BancoPulso instancia;

    private final PostgreSQLContainer<?> container;

    private BancoPulso(PostgreSQLContainer<?> container) {
        this.container = container;
    }

    /** Starts the container on the first call and migrates the schemas of the services that already exist. */
    public static synchronized BancoPulso iniciar() {
        if (instancia == null) {
            instancia = new BancoPulso(iniciarContainer());
            instancia.migrarServicos();
        }
        return instancia;
    }

    public String url() {
        return container.getJdbcUrl();
    }

    /** Superuser connection, for tests that prepare data in other services' schemas. */
    public DataSource admin() {
        return fonte(container.getUsername(), container.getPassword());
    }

    public DataSource como(Servico servico) {
        return fonte(servico.usuario(), servico.senha());
    }

    /** Runs SQL as the administrator. Tests use it to arrange and clean data. */
    public void executarComoAdmin(String sql) {
        try (Connection conexao = admin().getConnection(); Statement comando = conexao.createStatement()) {
            comando.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao executar SQL de teste: " + sql, e);
        }
    }

    private static PostgreSQLContainer<?> iniciarContainer() {
        PostgreSQLContainer<?> container = new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName(BANCO)
                .withUsername("pulso_admin")
                .withPassword("pulso_admin");
        for (String script : SCRIPTS_INICIAIS) {
            container.withCopyFileToContainer(MountableFile.forClasspathResource("pulso-banco/init/" + script),
                    "/docker-entrypoint-initdb.d/" + script);
        }
        container.start();
        return container;
    }

    /** Each service's Flyway runs as that service, exactly as it does when the service starts in production. */
    private void migrarServicos() {
        Path raiz = raizDoRepositorio();
        for (Servico servico : Servico.values()) {
            Path migracoes = raiz.resolve(servico.modulo()).resolve("src/main/resources/db/migration")
                    .resolve(servico.esquema());
            if (Files.isDirectory(migracoes)) {
                Flyway.configure()
                        .dataSource(como(servico))
                        .schemas(servico.esquema())
                        .locations("filesystem:" + migracoes.toAbsolutePath())
                        .load()
                        .migrate();
            }
        }
    }

    /** Maven runs tests inside the module folder, so the repository root is the first folder that has pulso-banco. */
    private static Path raizDoRepositorio() {
        Path pasta = Path.of("").toAbsolutePath();
        while (pasta != null && !Files.isDirectory(pasta.resolve("pulso-banco"))) {
            pasta = pasta.getParent();
        }
        if (pasta == null) {
            throw new IllegalStateException("Pasta pulso-banco não encontrada acima de " + Path.of("").toAbsolutePath());
        }
        return pasta;
    }

    private DataSource fonte(String usuario, String senha) {
        PGSimpleDataSource fonte = new PGSimpleDataSource();
        fonte.setUrl(url());
        fonte.setUser(usuario);
        fonte.setPassword(senha);
        return fonte;
    }
}
