package br.pucminas.trilha.plataforma;

import br.pucminas.trilha.plataforma.consumo.RegistroDeProcessados;
import br.pucminas.trilha.plataforma.consumo.RegistroJdbc;
import br.pucminas.trilha.plataforma.outbox.EnvioDeEventos;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import br.pucminas.trilha.plataforma.outbox.RelayDaOutbox;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Clock;

/** For the services with PostgreSQL: the outbox table, its relay and the processed-events table (section 9.3). */
@AutoConfiguration(after = {JdbcTemplateAutoConfiguration.class, DataSourceTransactionManagerAutoConfiguration.class,
        TransactionAutoConfiguration.class}, before = ConfiguracaoPlataforma.class)
@ConditionalOnClass(JdbcTemplate.class)
@ConditionalOnBean(DataSource.class)
public class ConfiguracaoJdbcDaPlataforma {

    @Bean
    Publicador publicador(JdbcTemplate jdbc, Clock relogio) {
        return new Publicador(jdbc, relogio);
    }

    @Bean
    RelayDaOutbox relayDaOutbox(JdbcTemplate jdbc, EnvioDeEventos envio, TransactionTemplate transacao, Clock relogio,
                                PlataformaProperties propriedades) {
        return new RelayDaOutbox(jdbc, envio, transacao, relogio, propriedades);
    }

    @Bean
    RegistroDeProcessados registroDeProcessados(JdbcTemplate jdbc, TransactionTemplate transacao) {
        return new RegistroJdbc(jdbc, transacao);
    }
}
