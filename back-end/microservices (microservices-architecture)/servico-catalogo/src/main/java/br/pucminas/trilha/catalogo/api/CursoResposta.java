package br.pucminas.trilha.catalogo.api;

import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.dominio.Modulo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CursoResposta(String id, String titulo, String descricao, String categoria, String nivel,
                            BigDecimal precoAvulso, String instrutorId, String instrutorNome, int versao, String status,
                            int duracaoTotalSegundos, Instant publicadoEm, List<Modulo> modulos) {

    static CursoResposta de(Curso curso) {
        return new CursoResposta(curso.id(), curso.conteudo().titulo(), curso.conteudo().descricao(),
                curso.conteudo().categoria(), curso.conteudo().nivel().name(), curso.precoAvulso(),
                curso.instrutorId(), curso.instrutorNome(), curso.versao(), curso.status().name(),
                curso.duracaoTotalSegundos(), curso.publicadoEm(), curso.modulos());
    }
}
