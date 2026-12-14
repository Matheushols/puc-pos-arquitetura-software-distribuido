package br.pucminas.chave.anuncios.dominio;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Endereco;
import org.jmolecules.ddd.annotation.Repository;

import java.util.List;
import java.util.Optional;

/** The collection of ads. No database detail leaks into the domain. */
@Repository
public interface Anuncios {

    Optional<Anuncio> porId(AnuncioId id);

    /** RN-A01: an ad that is not withdrawn already exists for this address. */
    boolean existeAtivoNoEndereco(Endereco endereco);

    List<Anuncio> disponiveis(String cidade, Integer quartosMinimos);

    /** Inserts a new ad or updates an existing one; refuses a stale version. */
    void salvar(Anuncio anuncio);
}
