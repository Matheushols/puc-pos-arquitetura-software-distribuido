package br.pucminas.volta.eventos;

import java.time.Instant;
import java.util.UUID;

/** The envelope shared by every event (section 8.3). The event itself goes in {@code dados}. */
public record Envelope<T extends Evento>(
        UUID eventoId,
        String tipo,
        int versao,
        Instant ocorridoEm,
        String chave,
        UUID correlacaoId,
        UUID causaId,
        String produtor,
        T dados) {

    public static <T extends Evento> Envelope<T> novo(T dados, String produtor, Causa causa, Instant agora) {
        TipoEvento tipo = TipoEvento.de(dados);
        return new Envelope<>(UUID.randomUUID(), tipo.name(), tipo.versao(), agora, dados.chave().toString(),
                causa.correlacaoId(), causa.causaId(), produtor, dados);
    }

    public Topico topico() {
        return TipoEvento.valueOf(tipo).topico();
    }
}
