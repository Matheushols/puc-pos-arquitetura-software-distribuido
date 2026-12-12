package br.pucminas.trilha.catalogo.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.math.BigDecimal;
import java.util.List;

/** contratos/eventos/esquemas/CursoPublicado.json */
public record CursoPublicado(String cursoId, int versao, String instrutorId, String instrutorNome, String titulo,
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
