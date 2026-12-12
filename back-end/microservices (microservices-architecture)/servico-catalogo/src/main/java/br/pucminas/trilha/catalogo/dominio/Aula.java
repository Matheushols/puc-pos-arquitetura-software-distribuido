package br.pucminas.trilha.catalogo.dominio;

/**
 * A lesson. The video stays with the external provider; the Trilha keeps only its id (section 3.2).
 * The id stays the same across versions, so the students' progress keeps pointing at the right lesson.
 */
public record Aula(String id, String titulo, int duracaoSegundos, String videoId) {
}
