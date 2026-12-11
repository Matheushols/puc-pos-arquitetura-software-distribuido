package br.pucminas.aval.api.credito;

/**
 * @param disponivel false when the bureau could not be reached after every retry: the policy then sends the
 *                   request to an analyst (section 16)
 * @param score      null when the bureau is unavailable
 */
public record ResultadoBiro(boolean disponivel, Integer score, boolean restricao) {

    public static ResultadoBiro indisponivel() {
        return new ResultadoBiro(false, null, false);
    }
}
