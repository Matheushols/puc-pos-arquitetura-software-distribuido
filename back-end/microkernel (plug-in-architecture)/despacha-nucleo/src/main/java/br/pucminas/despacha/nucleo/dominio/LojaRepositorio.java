package br.pucminas.despacha.nucleo.dominio;

import java.util.Optional;

/** Port: implemented outside the core, by the persistence of the app. */
public interface LojaRepositorio {

    Loja salvar(Loja loja);

    Optional<Loja> buscar(long id);

    boolean existeCnpj(String cnpj);
}
