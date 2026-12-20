package br.pucminas.balcao.lojas.prazos;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class PrazoDeSeparacaoTest {

    private static final ZoneId FORTALEZA = ZoneId.of("America/Fortaleza");

    @ParameterizedTest(name = "pago em {0}, pronto até {1}")
    @CsvSource({
        "2027-03-15T10:03:14, 2027-03-15T11:03:14",
        "2027-03-15T21:00:00, 2027-03-15T22:00:00",
        "2027-03-15T21:00:01, 2027-03-16T08:00:00",
        "2027-03-15T05:30:00, 2027-03-15T08:00:00"
    })
    void rn08(LocalDateTime pago, LocalDateTime pronto) {
        Instant prazo = new PrazoDeSeparacao(FORTALEZA, LocalTime.of(7, 0)).para(pago.atZone(FORTALEZA).toInstant());
        assertThat(prazo.atZone(FORTALEZA).toLocalDateTime()).isEqualTo(pronto);
    }
}
