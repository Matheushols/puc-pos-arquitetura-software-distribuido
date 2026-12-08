package br.pucminas.volta.notificacoes.dominio;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** RN17 (T30 at domain level), in São Paulo time. */
class HorarioDeSilencioTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private final HorarioDeSilencio silencio = new HorarioDeSilencio(SP, LocalTime.of(22, 0), LocalTime.of(8, 0));

    @ParameterizedTest(name = "{0} urgente={1} -> {2}")
    @CsvSource({
            "2026-12-05T23:00, false, 2026-12-06T08:00",
            "2026-12-05T22:00, false, 2026-12-06T08:00",
            "2026-12-06T03:15, false, 2026-12-06T08:00",
            "2026-12-06T07:59, false, 2026-12-06T08:00",
            "2026-12-06T08:00, false, 2026-12-06T08:00",
            "2026-12-05T21:59, false, 2026-12-05T21:59",
            "2026-12-05T23:00, true, 2026-12-05T23:00",
            "2026-12-31T23:30, false, 2027-01-01T08:00"})
    void naoUrgenteDaNoiteEsperaAsOito(LocalDateTime criada, boolean urgente, LocalDateTime esperado) {
        assertThat(silencio.agendarPara(criada.atZone(SP).toInstant(), urgente))
                .isEqualTo(esperado.atZone(SP).toInstant());
    }
}
