package br.pucminas.bloco.entidades;

/** Section 13.3. {@code REALIZADA} is never stored: it is what a confirmed booking is once its day has passed. */
public enum StatusReserva {
    CONFIRMADA, CANCELADA_SEM_CUSTO, CANCELADA_COM_TAXA, REALIZADA
}
