package br.pucminas.trilha.catalogo.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.math.BigDecimal;
import java.util.List;

/** contratos/eventos/esquemas/CursoAtualizado.json: a new version, or the nightly current state (section 9.2). */
public record CursoAtualizado(String cursoId, int versao, String instrutorId, String instrutorNome, String titulo,
                              String descricao, String categoria, String nivel, BigDecimal precoAvulso,
                              int duracaoTotalSegundos, List<AulaDoCurso> aulas) implements Evento {

    @Override
    public String topico() {
        return Topicos.CATALOGO;
    }

    @Override
    public String chave() {
        return cursoId;
    }
}
