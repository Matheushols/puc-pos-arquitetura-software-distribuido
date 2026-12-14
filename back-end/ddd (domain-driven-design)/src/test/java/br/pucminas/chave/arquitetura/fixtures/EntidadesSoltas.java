package br.pucminas.chave.arquitetura.fixtures;

import org.jmolecules.ddd.annotation.Repository;

import java.util.Optional;

/** T22 fixture: a repository of an inner entity, bypassing its aggregate root. */
@Repository
public interface EntidadesSoltas {

    Optional<EntidadeSolta> porId(String id);

    void salvar(EntidadeSolta entidade);
}
