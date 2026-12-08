package br.pucminas.volta.eventos.carteira;

import br.pucminas.volta.eventos.Evento;

import java.time.Instant;
import java.util.UUID;

/** A user signed up, invited by {@code indicadoPor} or by nobody (null). No personal data travels here. */
public record UsuarioCadastrado(UUID usuarioId, UUID indicadoPor, Instant cadastradoEm) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}
