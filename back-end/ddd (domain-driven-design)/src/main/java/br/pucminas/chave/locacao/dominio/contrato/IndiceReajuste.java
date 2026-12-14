package br.pucminas.chave.locacao.dominio.contrato;

import org.jmolecules.ddd.annotation.ValueObject;

/** The inflation index agreed in the lease. */
@ValueObject
public enum IndiceReajuste {
    IPCA,
    IGPM
}
