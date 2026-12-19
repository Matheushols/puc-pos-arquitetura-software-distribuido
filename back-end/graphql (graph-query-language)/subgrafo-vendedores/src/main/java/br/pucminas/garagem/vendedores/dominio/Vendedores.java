package br.pucminas.garagem.vendedores.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the domain needs from the database, always in batch. */
public interface Vendedores {

    List<Vendedor> porIds(Collection<UUID> ids);

    Map<UUID, Reputacao> reputacoes(Collection<UUID> vendedores);

    /** RN08: reading the phones records, in the same transaction, that this buyer saw them. */
    Map<UUID, String> revelarTelefones(Collection<UUID> vendedores, UUID compradorId);

    /** The sellers' own phones, without counting as a revealed contact. */
    Map<UUID, String> telefones(Collection<UUID> vendedores);

    Map<UUID, Integer> contatosRevelados(Collection<UUID> vendedores);
}
