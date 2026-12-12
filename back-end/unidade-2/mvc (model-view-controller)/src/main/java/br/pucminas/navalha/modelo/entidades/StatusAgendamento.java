package br.pucminas.navalha.modelo.entidades;

import java.util.Set;

public enum StatusAgendamento {
    AGUARDANDO_SINAL,
    CONFIRMADO,
    CONCLUIDO,
    CANCELADO,
    FALTA,
    EXPIRADO;

    /** Section 14: only these hold a slot, the same list as the exclusion constraint of section 8.4. */
    public static final Set<StatusAgendamento> ATIVOS = Set.of(AGUARDANDO_SINAL, CONFIRMADO);

    public boolean ocupaHorario() {
        return ATIVOS.contains(this);
    }
}
