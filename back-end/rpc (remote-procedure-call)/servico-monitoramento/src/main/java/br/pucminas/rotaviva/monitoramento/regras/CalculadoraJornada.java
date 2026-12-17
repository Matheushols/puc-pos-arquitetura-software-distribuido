package br.pucminas.rotaviva.monitoramento.regras;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * RN08 to RN10, counted only from the vehicle's positions (the app's pause button does not count).
 *
 * <p>The interval between two positions is driving when the vehicle was moving at the first of them
 * (above 5 km/h). Stops shorter than 30 minutes do not reset the counter; the 30th minute stopped does.
 * The warning comes 15 minutes before the limit, and the limit alert at 5h30.
 */
public final class CalculadoraJornada {

    public enum TipoEvento { AVISO, LIMITE, PAUSA_CUMPRIDA }

    /** @param restante time left before the limit, for the warning */
    public record Evento(TipoEvento tipo, Duration restante) {
    }

    /**
     * @param direcao driving time added by this position (daily totals)
     * @param parado  stopped time added by this position (daily totals)
     */
    public record Resultado(EstadoJornada estado, List<Evento> eventos, Duration direcao, Duration parado) {
    }

    private final RegraDeJornada regra;

    public CalculadoraJornada(RegraDeJornada regra) {
        this.regra = regra;
    }

    public Resultado registrar(EstadoJornada anterior, Instant instante, int velocidadeKmh) {
        Duration direcaoContinua = anterior.direcaoContinua();
        Duration direcaoAgora = Duration.ZERO;
        Duration paradoAgora = Duration.ZERO;
        if (anterior.ultimaPosicao() != null) {
            Duration intervalo = Duration.between(anterior.ultimaPosicao(), instante);
            if (regra.emMovimento(anterior.ultimaVelocidade())) {
                direcaoAgora = intervalo;
                direcaoContinua = direcaoContinua.plus(intervalo);
            } else {
                paradoAgora = intervalo;
            }
        }

        List<Evento> eventos = new ArrayList<>();
        boolean avisoEmitido = anterior.avisoEmitido();
        boolean limiteEmitido = anterior.limiteEmitido();
        Instant paradoDesde = null;
        if (!regra.emMovimento(velocidadeKmh)) {
            paradoDesde = anterior.paradoDesde() == null ? instante : anterior.paradoDesde();
            boolean pausaCumprida = Duration.between(paradoDesde, instante).compareTo(regra.pausaMinima()) >= 0;
            if (pausaCumprida && !direcaoContinua.isZero()) {
                direcaoContinua = Duration.ZERO;
                avisoEmitido = false;
                limiteEmitido = false;
                eventos.add(new Evento(TipoEvento.PAUSA_CUMPRIDA, Duration.ZERO));
            }
        }
        if (!avisoEmitido && direcaoContinua.compareTo(regra.momentoDoAviso()) >= 0
                && direcaoContinua.compareTo(regra.limiteDirecaoContinua()) < 0) {
            avisoEmitido = true;
            eventos.add(new Evento(TipoEvento.AVISO, regra.limiteDirecaoContinua().minus(direcaoContinua)));
        }
        if (!limiteEmitido && direcaoContinua.compareTo(regra.limiteDirecaoContinua()) >= 0) {
            avisoEmitido = true;
            limiteEmitido = true;
            eventos.add(new Evento(TipoEvento.LIMITE, Duration.ZERO));
        }
        EstadoJornada estado = new EstadoJornada(direcaoContinua, instante, velocidadeKmh, paradoDesde,
                avisoEmitido, limiteEmitido);
        return new Resultado(estado, List.copyOf(eventos), direcaoAgora, paradoAgora);
    }
}
