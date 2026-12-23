package br.coop.sol.compensacao.interno;

import br.coop.sol.BancoDeTeste;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.containers.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** The real migrations in a database of their own, without Spring: only the calculation is under test. */
final class BancoDoCalculo {

    static final String DISTRIBUIDORA = "Norte Energia";
    static final JdbcClient JDBC = iniciar();
    static final RepositorioDeDemonstrativos DEMONSTRATIVOS = new RepositorioDeDemonstrativos(JDBC);

    private BancoDoCalculo() {
    }

    private static JdbcClient iniciar() {
        PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(BancoDeTeste.IMAGEM);
        postgres.start();
        HikariDataSource fonte = new HikariDataSource();
        fonte.setJdbcUrl(postgres.getJdbcUrl());
        fonte.setUsername(postgres.getUsername());
        fonte.setPassword(postgres.getPassword());
        Flyway.configure().dataSource(fonte).load().migrate();
        JdbcClient jdbc = JdbcClient.create(fonte);
        // The generated cases begin in 2023, before the discount of the example.
        jdbc.sql("INSERT INTO compensacao.desconto_da_assinatura VALUES ('2020-01-01', 15)").update();
        return jdbc;
    }

    static UUID usina(LocalDate conexao) {
        return usina(DISTRIBUIDORA, conexao);
    }

    static UUID usina(String distribuidora, LocalDate conexao) {
        UUID id = UUID.randomUUID();
        JDBC.sql("INSERT INTO compensacao.usina VALUES (?, ?, ?)").params(id, distribuidora, conexao).update();
        return id;
    }

    static BigDecimal valorPorKwh(String distribuidora, LocalDate conexao, YearMonth mes) {
        return (BigDecimal) JDBC.sql("SELECT compensacao.valor_por_kwh(?, ?, ?) AS valor")
                .params(distribuidora, conexao, mes.toString()).query().singleRow().get("valor");
    }

    static void tarifa(String distribuidora, LocalDate desde, BigDecimal total, BigDecimal fioB) {
        JDBC.sql("INSERT INTO compensacao.tarifa_vigencia VALUES (?, ?, ?, ?)")
                .params(distribuidora, desde, total, fioB).update();
    }

    static void regra(String distribuidora, boolean proporcional) {
        JDBC.sql("INSERT INTO compensacao.regra_de_vigencia VALUES (?, ?)")
                .params(distribuidora, proporcional ? "PROPORCIONAL_AOS_DIAS" : "INICIO_DO_MES").update();
    }
}
