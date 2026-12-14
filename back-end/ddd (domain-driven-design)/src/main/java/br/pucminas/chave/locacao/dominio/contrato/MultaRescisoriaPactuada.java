package br.pucminas.chave.locacao.dominio.contrato;

import org.jmolecules.ddd.annotation.ValueObject;

/** RN-L10: the early termination penalty agreed in the lease, in rents in force (the platform's default is 3). */
@ValueObject
public record MultaRescisoriaPactuada(int alugueis) {

    public MultaRescisoriaPactuada {
        if (alugueis < 0) throw new IllegalArgumentException("Multa rescisória negativa");
    }
}
