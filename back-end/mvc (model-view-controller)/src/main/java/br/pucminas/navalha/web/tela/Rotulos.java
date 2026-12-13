package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.TipoCelula;
import br.pucminas.navalha.modelo.valores.StatusAgendamento;

import java.util.Locale;

/** Words and CSS classes for states the model already decided. */
public final class Rotulos {

    private Rotulos() {
    }

    public static String status(StatusAgendamento status) {
        return switch (status) {
            case AGUARDANDO_SINAL -> "Aguardando sinal";
            case CONFIRMADO -> "Confirmado";
            case CONCLUIDO -> "Concluído";
            case CANCELADO -> "Cancelado";
            case FALTA -> "Falta";
            case EXPIRADO -> "Expirado";
        };
    }

    public static String classe(StatusAgendamento status) {
        return "status-" + status.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static String classe(TipoCelula tipo) {
        return "celula-" + tipo.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
