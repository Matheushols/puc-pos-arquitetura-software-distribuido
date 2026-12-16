package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.Relogio;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** A frozen clock in Belo Horizonte, moved by hand. */
public class RelogioFalso implements Relogio {

    public static final ZoneId BELO_HORIZONTE = ZoneId.of("America/Sao_Paulo");

    private Instant agora;

    public RelogioFalso(String dataHoraLocal) {
        irPara(dataHoraLocal);
    }

    /** "2027-01-05T10:00", in Belo Horizonte. */
    public void irPara(String dataHoraLocal) {
        agora = LocalDateTime.parse(dataHoraLocal).atZone(BELO_HORIZONTE).toInstant();
    }

    @Override
    public Instant agora() {
        return agora;
    }

    @Override
    public ZoneId fuso() {
        return BELO_HORIZONTE;
    }
}
