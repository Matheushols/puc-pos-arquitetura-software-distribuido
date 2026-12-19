package br.pucminas.garagem.plataforma.paginacao;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;

/** Position in a list ordered by instant and id: stable even while items come and go. Opaque to the client. */
public record Cursor(Instant instante, UUID id) {

    private static final long MICROS_POR_SEGUNDO = 1_000_000L;
    private static final int NANOS_POR_MICRO = 1_000;

    public String codificar() {
        long micros = ChronoUnit.MICROS.between(Instant.EPOCH, instante);
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString((micros + "|" + id).getBytes(StandardCharsets.UTF_8));
    }

    /** Null in, null out: no cursor means the first page. */
    public static Cursor decodificar(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            String[] partes = new String(Base64.getUrlDecoder().decode(texto), StandardCharsets.UTF_8).split("\\|");
            long micros = Long.parseLong(partes[0]);
            Instant instante = Instant.ofEpochSecond(Math.floorDiv(micros, MICROS_POR_SEGUNDO),
                    Math.floorMod(micros, MICROS_POR_SEGUNDO) * NANOS_POR_MICRO);
            return new Cursor(instante, UUID.fromString(partes[1]));
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            throw ErroDeOperacao.entradaInvalida("Cursor inválido");
        }
    }
}
