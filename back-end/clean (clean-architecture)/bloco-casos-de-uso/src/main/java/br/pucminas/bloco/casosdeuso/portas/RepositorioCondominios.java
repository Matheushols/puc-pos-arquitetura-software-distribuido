package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.CondominioId;

import java.util.List;
import java.util.Optional;

public interface RepositorioCondominios {

    Optional<Condominio> porId(CondominioId id);

    List<CondominioId> todos();

    void salvar(Condominio condominio);

    /**
     * Locks the condominium until the end of the current unit of work, so closing a month and adding an expense to
     * it never interleave (RN05). Returns {@code false} when the condominium does not exist.
     */
    boolean bloquear(CondominioId id);
}
