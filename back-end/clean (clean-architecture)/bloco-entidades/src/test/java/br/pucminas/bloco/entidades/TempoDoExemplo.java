package br.pucminas.bloco.entidades;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

final class TempoDoExemplo {

    static final ZoneId BELO_HORIZONTE = ZoneId.of("America/Sao_Paulo");

    private TempoDoExemplo() {
    }

    /** 05/01/2027 at 10:00 in Belo Horizonte (section 15.5). */
    static Instant agora() {
        return em("2027-01-05T10:00");
    }

    static Instant em(String dataHoraLocal) {
        return LocalDateTime.parse(dataHoraLocal).atZone(BELO_HORIZONTE).toInstant();
    }
}
