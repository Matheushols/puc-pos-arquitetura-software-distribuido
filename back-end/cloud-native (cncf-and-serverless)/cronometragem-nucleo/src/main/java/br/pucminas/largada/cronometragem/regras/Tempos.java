package br.pucminas.largada.cronometragem.regras;

import java.time.Duration;

/** @param motivo why a result needs the organizer, for the screen of the review */
public record Tempos(Duration bruto, Duration liquido, StatusResultado status, String motivo) {
}
