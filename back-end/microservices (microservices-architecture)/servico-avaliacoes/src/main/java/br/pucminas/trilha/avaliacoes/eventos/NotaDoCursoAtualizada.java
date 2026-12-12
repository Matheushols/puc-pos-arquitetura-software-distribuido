package br.pucminas.trilha.avaliacoes.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.math.BigDecimal;

/** contratos/eventos/esquemas/NotaDoCursoAtualizada.json: nota is null while the course is "novo". */
public record NotaDoCursoAtualizada(String cursoId, BigDecimal nota, int totalAvaliacoes, boolean novo)
        implements Evento {

    @Override
    public String topico() {
        return "avaliacoes";
    }

    @Override
    public String chave() {
        return cursoId;
    }
}
