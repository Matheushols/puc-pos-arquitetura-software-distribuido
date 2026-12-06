package br.pucminas.despacha.nucleo.cep;

import java.util.List;
import java.util.Optional;

/** Port to the ZIP range table kept by the platform administrator. */
public interface TabelaCep {

    Optional<CidadeCep> buscar(String cep);

    List<FaixaCep> faixas();
}
