package br.pucminas.hospeda.dominio;

import java.time.LocalTime;

/** The guest's data: the only part of a booking a partner may change (RN07). */
public record Hospede(String nome, String email, String telefone, LocalTime chegadaPrevista, String observacoes) {
}
