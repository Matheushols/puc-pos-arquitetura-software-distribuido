package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.ContratoId;
import org.jmolecules.ddd.annotation.Repository;

import java.util.Optional;

@Repository
public interface ContasCaucao {

    Optional<ContaCaucao> porId(ContratoId contratoId);

    void salvar(ContaCaucao conta);
}
