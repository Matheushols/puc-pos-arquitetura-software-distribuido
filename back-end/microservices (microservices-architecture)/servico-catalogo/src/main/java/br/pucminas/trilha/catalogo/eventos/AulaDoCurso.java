package br.pucminas.trilha.catalogo.eventos;

/** A lesson as the other services see it: Aprendizado needs the order and the duration (RN07). */
public record AulaDoCurso(String aulaId, int modulo, int ordem, String titulo, int duracaoSegundos) {
}
