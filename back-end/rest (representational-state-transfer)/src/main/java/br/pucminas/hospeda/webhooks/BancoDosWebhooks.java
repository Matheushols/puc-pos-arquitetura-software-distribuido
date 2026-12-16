package br.pucminas.hospeda.webhooks;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Section 12, bulkhead: the dispatcher talks to slow partners while holding its rows, so it gets a pool of its own.
 * However slow the partners are, the API's connections are never used up by webhooks.
 */
@Configuration
class BancoDosWebhooks {

    /** The API's pool: the one every repository, Flyway and the transaction manager use. */
    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource.hikari")
    HikariDataSource dataSource(DataSourceProperties propriedades) {
        return propriedades.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    /** Not a default candidate, so nothing else picks it up by type. */
    @Bean(defaultCandidate = false)
    HikariDataSource dataSourceDosWebhooks(DataSourceProperties propriedades) {
        HikariDataSource pool = propriedades.initializeDataSourceBuilder().type(HikariDataSource.class).build();
        pool.setPoolName("webhooks");
        pool.setMaximumPoolSize(2);
        return pool;
    }

    @Bean
    AcessoAoBancoDosWebhooks acessoAoBancoDosWebhooks(@Qualifier("dataSourceDosWebhooks") HikariDataSource pool) {
        return AcessoAoBancoDosWebhooks.sobre(pool);
    }

    record AcessoAoBancoDosWebhooks(JdbcClient jdbc, TransactionTemplate transacao) {

        static AcessoAoBancoDosWebhooks sobre(HikariDataSource pool) {
            return new AcessoAoBancoDosWebhooks(JdbcClient.create(pool),
                    new TransactionTemplate(new DataSourceTransactionManager(pool)));
        }
    }
}
