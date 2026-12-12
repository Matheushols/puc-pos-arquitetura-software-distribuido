package br.pucminas.trilha.assinaturas.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.util.UUID;

/** contratos/eventos/esquemas/AssinaturaSuspensa.json */
public record AssinaturaSuspensa(UUID assinaturaId, String alunoId, String motivo) implements Evento {

    @Override
    public String topico() {
        return "assinaturas";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
