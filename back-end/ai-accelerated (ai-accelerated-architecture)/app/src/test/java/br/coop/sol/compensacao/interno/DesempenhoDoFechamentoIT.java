package br.coop.sol.compensacao.interno;

import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import static br.coop.sol.compensacao.interno.BancoDoCalculo.DEMONSTRATIVOS;
import static br.coop.sol.compensacao.interno.BancoDoCalculo.JDBC;
import static org.assertj.core.api.Assertions.assertThat;

/** T09. The batch takes seconds, so it runs in every build instead of only at night. */
class DesempenhoDoFechamentoIT {

    private static final Logger log = LoggerFactory.getLogger(DesempenhoDoFechamentoIT.class);
    private static final int ASSINANTES = 40_000;
    private static final YearMonth MES = YearMonth.of(2027, 9);

    @Test
    void t09QuarentaMilAssinantesEmMenosDe5Minutos() {
        UUID usina = BancoDoCalculo.usina(LocalDate.of(2024, 8, 15));
        JDBC.sql("""
                        INSERT INTO compensacao.participante
                        SELECT ?, ?, 'PERF-' || n, 0.01 FROM generate_series(1, ?) n""")
                .params(usina, MES.toString(), ASSINANTES).update();
        JDBC.sql("""
                        INSERT INTO compensacao.compensacao
                        SELECT 'PERF-' || n, ?, round((random() * 300)::numeric, 2), 0 FROM generate_series(1, ?) n""")
                .params(MES.toString(), ASSINANTES).update();

        Instant inicio = Instant.now();
        DEMONSTRATIVOS.calcular(usina, MES);
        Duration tempo = Duration.between(inicio, Instant.now());

        log.info("T09: {} demonstrativos em {} ms", ASSINANTES, tempo.toMillis());
        assertThat(JDBC.sql("SELECT count(*) FROM compensacao.demonstrativo WHERE usina_id = ?").param(usina)
                .query(Integer.class).single()).isEqualTo(ASSINANTES);
        assertThat(tempo).isLessThan(Duration.ofMinutes(5));
    }
}
