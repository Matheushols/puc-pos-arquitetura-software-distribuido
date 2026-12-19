package br.pucminas.garagem.anuncios.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface Fotos {

    Map<UUID, Foto> capas(Collection<UUID> anuncios);

    Map<UUID, List<Foto>> dosAnuncios(Collection<UUID> anuncios);

    int contar(UUID anuncioId);

    void acrescentar(UUID anuncioId, int aPartirDe, List<String> urls);
}
