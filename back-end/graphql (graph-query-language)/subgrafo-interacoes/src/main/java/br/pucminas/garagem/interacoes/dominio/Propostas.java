package br.pucminas.garagem.interacoes.dominio;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import br.pucminas.garagem.plataforma.paginacao.Pagina;

public interface Propostas {

    /** False when the buyer already has an open negotiation on the ad. */
    boolean incluir(Proposta proposta);

    Optional<Proposta> travar(UUID id);

    void atualizar(Proposta proposta);

    int expirar(Instant agora);

    /** The ad is no longer for sale: every negotiation in progress ends. */
    void cancelarDoAnuncio(UUID anuncioId);

    Map<UUID, List<Proposta>> dosAnuncios(Collection<UUID> anuncios);

    Map<UUID, Integer> totais(Collection<UUID> anuncios);

    List<Proposta> doComprador(UUID compradorId, Pagina pagina);

    int contarDoComprador(UUID compradorId);
}
