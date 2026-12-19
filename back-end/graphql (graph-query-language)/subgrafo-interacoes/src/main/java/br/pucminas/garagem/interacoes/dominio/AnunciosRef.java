package br.pucminas.garagem.interacoes.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnunciosRef {

    Optional<AnuncioRef> porId(UUID id);

    /** Holds the copy until the transaction ends, so the price and the status cannot change under a command. */
    Optional<AnuncioRef> travar(UUID id);

    List<AnuncioRef> porIds(Collection<UUID> ids);

    void guardar(AnuncioRef anuncio, java.time.Instant quando);
}
