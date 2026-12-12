package br.pucminas.trilha.assinaturas.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.util.UUID;

/** contratos/eventos/esquemas/AcessoConcedido.json: cursoId is null for the subscription. */
public record AcessoConcedido(String alunoId, String origem, UUID referenciaId, String cursoId) implements Evento {

    @Override
    public String topico() {
        return "assinaturas";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
