package br.pucminas.volta.eventos.antifraude;

import br.pucminas.volta.eventos.Evento;

import java.util.List;
import java.util.UUID;

/** The automatic fraud rules were applied to a registered purchase (RN08). */
public record CompraAvaliada(UUID compraId, UUID usuarioId, Resultado resultado, List<String> regrasDisparadas) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}
