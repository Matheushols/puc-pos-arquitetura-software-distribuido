package br.pucminas.trilha.aprendizado.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.util.UUID;

/** contratos/eventos/esquemas/ProgressoMarcado.json: the student passed 30% (RN13). */
public record ProgressoMarcado(UUID matriculaId, String alunoId, String cursoId, double percentual) implements Evento {

    @Override
    public String topico() {
        return "aprendizado";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
