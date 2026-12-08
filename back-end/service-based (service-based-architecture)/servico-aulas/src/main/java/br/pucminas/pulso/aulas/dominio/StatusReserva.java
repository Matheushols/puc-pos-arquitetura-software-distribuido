package br.pucminas.pulso.aulas.dominio;

/** Reservation life cycle (section 13.3). */
public enum StatusReserva {
    CONFIRMADA,
    EM_FILA,
    CANCELADA,
    CANCELADA_TARDE,
    PRESENTE,
    FALTA,
    EXPIRADA
}
