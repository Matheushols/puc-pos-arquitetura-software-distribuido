package br.pucminas.rotaviva.plataforma.teste;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** The same PostGIS image as the Compose file, shared by the test classes of a module (section 19.1). */
public final class PostgisDeTeste {

    public static final DockerImageName IMAGEM =
            DockerImageName.parse("postgis/postgis:16-3.4-alpine").asCompatibleSubstituteFor("postgres");

    private static final PostgreSQLContainer<?> BANCO = new PostgreSQLContainer<>(IMAGEM)
            .withDatabaseName("rotaviva")
            .withUsername("rotaviva")
            .withPassword("rotaviva");

    private PostgisDeTeste() {
    }

    public static synchronized PostgreSQLContainer<?> banco() {
        if (!BANCO.isRunning()) {
            BANCO.start();
        }
        return BANCO;
    }

    public static void registrar(DynamicPropertyRegistry propriedades) {
        PostgreSQLContainer<?> banco = banco();
        propriedades.add("spring.datasource.url", banco::getJdbcUrl);
        propriedades.add("spring.datasource.username", banco::getUsername);
        propriedades.add("spring.datasource.password", banco::getPassword);
    }
}
