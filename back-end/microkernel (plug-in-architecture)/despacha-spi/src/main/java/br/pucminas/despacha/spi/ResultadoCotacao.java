package br.pucminas.despacha.spi;

/** Exactly two outcomes: the carrier serves the destination with options, or it does not and says why. */
public sealed interface ResultadoCotacao permits Atende, NaoAtende {
}
