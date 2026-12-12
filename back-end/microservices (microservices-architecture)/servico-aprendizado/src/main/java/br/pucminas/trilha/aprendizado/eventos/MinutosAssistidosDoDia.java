package br.pucminas.trilha.aprendizado.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.time.LocalDate;

/** contratos/eventos/esquemas/MinutosAssistidosDoDia.json: aggregated at midnight, already limited by RN09. */
public record MinutosAssistidosDoDia(String alunoId, String cursoId, LocalDate dia, int segundos, String origem) implements Evento {

    @Override
    public String topico() {
        return "aprendizado";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
