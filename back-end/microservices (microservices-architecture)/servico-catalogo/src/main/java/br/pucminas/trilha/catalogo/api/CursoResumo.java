package br.pucminas.trilha.catalogo.api;

import br.pucminas.trilha.catalogo.dominio.Curso;

import java.math.BigDecimal;

/** contratos/apis/catalogo-destaques.openapi.yaml: what Busca shows when OpenSearch is down. */
public record CursoResumo(String cursoId, String titulo, String descricao, String categoria, String nivel,
                          BigDecimal precoAvulso, int duracaoHoras) {

    static CursoResumo de(Curso curso) {
        int horas = (curso.duracaoTotalSegundos() + 3599) / 3600;
        return new CursoResumo(curso.id(), curso.conteudo().titulo(), curso.conteudo().descricao(),
                curso.conteudo().categoria(), curso.conteudo().nivel().name(), curso.precoAvulso(), horas);
    }
}
