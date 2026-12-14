package br.pucminas.chave.plataforma.migracoes;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Section 22.3: each module has its own migrations, in {@code db/<module>}, applied only to its own schema and
 * with its own history table. The Flyway that Spring Boot configures (URL, owner user, placeholders) is the
 * template; this strategy runs one copy of it per module.
 */
@Configuration
public class MigracoesDosModulos {

    /** In dependency order: the event registry first, then the contexts. */
    public static final List<String> MODULOS = List.of("modulith", "anuncios", "locacao", "financeiro", "vistorias");

    @Bean
    FlywayMigrationStrategy migrarCadaModulo() {
        return flyway -> porModulo(flyway).forEach(Flyway::migrate);
    }

    /** Drops and recreates every schema. Used by the tests, where {@code clean} is enabled. */
    public static void recriar(Flyway modelo) {
        List<Flyway> modulos = porModulo(modelo);
        modulos.reversed().forEach(Flyway::clean);
        modulos.forEach(Flyway::migrate);
    }

    private static List<Flyway> porModulo(Flyway modelo) {
        return MODULOS.stream()
                .map(modulo -> new FluentConfiguration(modelo.getConfiguration().getClassLoader())
                        .configuration(modelo.getConfiguration())
                        .schemas(modulo)
                        .defaultSchema(modulo)
                        .locations("classpath:db/" + modulo)
                        .load())
                .toList();
    }
}
