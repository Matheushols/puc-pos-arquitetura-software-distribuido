package br.pucminas.navalha.modelo.dados;

import java.time.LocalTime;
import java.util.List;

/** A free start and the professionals who are free at it, in alphabetical order (RN05). */
public record HorarioLivre(LocalTime hora, List<String> profissionais) {
}
