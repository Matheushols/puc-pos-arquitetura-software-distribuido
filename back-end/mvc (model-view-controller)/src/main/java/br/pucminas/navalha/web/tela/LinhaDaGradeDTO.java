package br.pucminas.navalha.web.tela;

import java.util.List;

/** One 10-minute row of the agenda: the time and one cell per professional. */
public record LinhaDaGradeDTO(String hora, boolean horaCheia, List<CelulaDTO> celulas) {
}
