package br.pucminas.bloco.casosdeuso.portas;

/** What the boleto provider returns after registering a charge. */
public record BoletoRegistrado(String nossoNumero, String linhaDigitavel) {
}
