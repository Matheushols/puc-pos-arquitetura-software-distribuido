package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.ContratoId;
import org.jmolecules.ddd.annotation.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContratosFinanceiros {

    Optional<ContratoFinanceiro> porId(ContratoId id);

    /** Leases still being billed. */
    List<ContratoId> naoAcertados();

    void salvar(ContratoFinanceiro contrato);
}
