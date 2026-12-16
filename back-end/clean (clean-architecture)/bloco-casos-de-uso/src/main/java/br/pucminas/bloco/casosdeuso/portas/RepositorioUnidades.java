package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.List;
import java.util.Optional;

public interface RepositorioUnidades {

    /** In the order of their identification. */
    List<Unidade> doCondominio(CondominioId condominio);

    Optional<Unidade> porId(UnidadeId id);

    void salvarTodas(List<Unidade> unidades);
}
