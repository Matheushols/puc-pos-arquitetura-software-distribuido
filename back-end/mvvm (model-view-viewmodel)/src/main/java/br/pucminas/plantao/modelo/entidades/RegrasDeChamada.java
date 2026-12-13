package br.pucminas.plantao.modelo.entidades;

import java.time.Duration;

/** RN10: how many times a patient is called, and how long apart, before the visit counts as walked out. */
public record RegrasDeChamada(int chamadasMaximas, Duration intervalo) {

    public static final RegrasDeChamada PADRAO = new RegrasDeChamada(3, Duration.ofMinutes(2));
}
