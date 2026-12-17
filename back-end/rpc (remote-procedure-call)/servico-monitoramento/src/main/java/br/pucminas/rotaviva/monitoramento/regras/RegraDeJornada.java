package br.pucminas.rotaviva.monitoramento.regras;

import java.time.Duration;

/**
 * Configurable values of RN08 and RN09, inspired by art. 67-C of the Brazilian traffic code
 * (didactic values: see the legal notice of the README).
 */
public record RegraDeJornada(
        Duration limiteDirecaoContinua,
        Duration avisoAntes,
        Duration pausaMinima,
        int velocidadeEmMovimentoKmh) {

    public Duration momentoDoAviso() {
        return limiteDirecaoContinua.minus(avisoAntes);
    }

    public boolean emMovimento(int velocidadeKmh) {
        return velocidadeKmh > velocidadeEmMovimentoKmh;
    }
}
