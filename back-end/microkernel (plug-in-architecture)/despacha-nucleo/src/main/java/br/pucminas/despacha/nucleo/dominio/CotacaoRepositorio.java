package br.pucminas.despacha.nucleo.dominio;

import java.util.Optional;

public interface CotacaoRepositorio {

    /** Stores the quote with its options and plugin results at once and returns it with the generated ids. */
    Cotacao salvar(Cotacao cotacao);

    Optional<Cotacao> buscar(long id);
}
