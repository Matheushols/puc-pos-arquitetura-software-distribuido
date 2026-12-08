package br.pucminas.volta.eventos.antifraude;

import br.pucminas.volta.eventos.Evento;

import java.util.UUID;

/** An analyst approved or rejected a suspicious purchase (RN09). */
public record AnaliseConcluida(UUID compraId, UUID usuarioId, boolean aprovada) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}
