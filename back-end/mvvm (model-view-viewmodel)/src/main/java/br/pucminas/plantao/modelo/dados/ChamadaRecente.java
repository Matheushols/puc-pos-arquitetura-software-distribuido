package br.pucminas.plantao.modelo.dados;

import java.time.Instant;

/** RF09: what the waiting-room TV may show of a call. No name, no colour, no complaint (section 18). */
public record ChamadaRecente(String senha, String consultorio, Instant em) {
}
