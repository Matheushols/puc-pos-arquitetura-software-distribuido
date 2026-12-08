package br.pucminas.pulso.matriculas.dominio;

import java.util.Set;

/** Enrollment life cycle (section 13.1). Financial blocking is not a status here: it belongs to Financeiro. */
public enum StatusMatricula {
    AGUARDANDO_COBRANCA,
    ATIVA,
    CONGELADA,
    CANCELADA,
    ENCERRADA;

    /** RN02: the statuses that count as the student's one enrollment in force. */
    public static final Set<StatusMatricula> VIGENTES = Set.of(AGUARDANDO_COBRANCA, ATIVA, CONGELADA);
}
