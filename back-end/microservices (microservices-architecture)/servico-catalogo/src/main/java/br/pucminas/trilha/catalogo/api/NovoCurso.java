package br.pucminas.trilha.catalogo.api;

import br.pucminas.trilha.catalogo.dominio.Aula;
import br.pucminas.trilha.catalogo.dominio.Conteudo;
import br.pucminas.trilha.catalogo.dominio.Modulo;
import br.pucminas.trilha.catalogo.dominio.Nivel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** The body of POST and PUT /api/v1/cursos. Format checks here; RN01 and RN04 are checked by the domain. */
public record NovoCurso(
        @NotBlank @Size(max = 120) String titulo,
        @Size(max = 4000) String descricao,
        @NotBlank @Size(max = 40) String categoria,
        @NotNull Nivel nivel,
        @NotNull BigDecimal precoAvulso,
        @NotNull @Valid List<ModuloPedido> modulos) {

    public record ModuloPedido(@NotBlank @Size(max = 120) String titulo, @NotNull @Valid List<AulaPedido> aulas) {
    }

    /** @param id only when editing: keeps the lesson, and with it the progress of enrolled students */
    public record AulaPedido(@Size(max = 40) String id, @NotBlank @Size(max = 120) String titulo, int duracaoSegundos,
                             @NotBlank @Size(max = 80) String videoId) {
    }

    Conteudo paraConteudo() {
        return new Conteudo(titulo, descricao, categoria, nivel, precoAvulso, modulos.stream()
                .map(modulo -> new Modulo(modulo.titulo(), modulo.aulas().stream()
                        .map(aula -> new Aula(aula.id(), aula.titulo(), aula.duracaoSegundos(), aula.videoId()))
                        .toList()))
                .toList());
    }
}
