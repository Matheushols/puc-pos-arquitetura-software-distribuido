package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import br.pucminas.garagem.plataforma.paginacao.Pagina;

/** What the domain needs from the database. Everything that feeds a related field comes in batch. */
public interface Anuncios {

    List<Anuncio> buscar(FiltroAnuncios filtro, Pagina pagina);

    int contar(FiltroAnuncios filtro);

    Optional<Anuncio> porId(UUID id);

    List<Anuncio> porIds(Collection<UUID> ids);

    /** Any status. */
    List<Anuncio> doVendedor(UUID vendedorId, Pagina pagina);

    int contarDoVendedor(UUID vendedorId);

    /** Active ads of many sellers in a single query. */
    Map<UUID, List<Anuncio>> ativosDosVendedores(Collection<UUID> vendedores, Pagina pagina);

    Map<UUID, Integer> contarAtivos(Collection<UUID> vendedores);

    Map<UUID, List<AlteracaoDePreco>> historicos(Collection<UUID> anuncios);

    void somarVisualizacao(UUID id);

    /** Serializes the activations of a seller until the transaction ends, so two requests cannot both pass RN01. */
    void travarVendedor(UUID vendedorId);

    /** Reads the current state and locks the row until the transaction ends. */
    Optional<Anuncio> travar(UUID id);

    void inserir(Anuncio anuncio, String placa);

    void mudarPreco(UUID id, BigDecimal anterior, BigDecimal novo, Instant quando);

    void mudarStatus(UUID id, StatusAnuncio status);

    /** First publication of a draft: it enters the search as a new ad. */
    void publicarRascunho(UUID id, Instant quando);
}
