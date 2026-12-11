package br.pucminas.aval.api.pagamentos;

/** A temporary failure never shows up here: Pagamentos answers 503 and the flow retries the activity. */
public record ResultadoPix(StatusPix status, String idFimAFim, String motivo) {

    public boolean pago() {
        return status == StatusPix.PAGO;
    }
}
