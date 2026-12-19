package br.pucminas.garagem.interacoes.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import br.pucminas.garagem.plataforma.paginacao.Pagina;

public interface Favoritos {

    /** Favoriting twice changes nothing. */
    void incluir(Favorito favorito);

    void remover(UUID compradorId, UUID anuncioId);

    List<Favorito> doComprador(UUID compradorId, Pagina pagina);

    int contarDoComprador(UUID compradorId);

    Map<UUID, Integer> totais(Collection<UUID> anuncios);

    Set<UUID> favoritados(UUID compradorId, Collection<UUID> anuncios);
}
