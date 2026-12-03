package br.pucminas.rango.business.regras;

/** The actions that move an order through its life cycle; the API exposes one endpoint per action. */
public enum AcaoPedido {
    CONFIRMAR,
    INICIAR_PREPARO,
    DESPACHAR,
    ENTREGAR,
    CANCELAR,
    RECUSAR,
    EXPIRAR
}
