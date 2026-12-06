package br.pucminas.despacha.spi;

/** A business answer, not an error: "I do not deliver there" does not count as a plugin failure. */
public record NaoAtende(String motivo) implements ResultadoCotacao {
}
