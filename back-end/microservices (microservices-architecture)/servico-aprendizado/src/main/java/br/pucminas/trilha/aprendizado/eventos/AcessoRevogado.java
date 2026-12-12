package br.pucminas.trilha.aprendizado.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.util.UUID;

/** contratos/eventos/esquemas/AcessoRevogado.json */
public record AcessoRevogado(UUID matriculaId, String alunoId, String cursoId, String motivo) implements Evento {

    @Override
    public String topico() {
        return "aprendizado";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
