package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;

/** Guarantee by surety: a guarantor signs the lease too. */
@ValueObject
public record Fianca(Cpf fiador, Dinheiro rendaFiador) implements Garantia {

    public Fianca {
        Objects.requireNonNull(fiador, "fiador");
        if (rendaFiador == null || !rendaFiador.ehPositivo()) {
            throw new IllegalArgumentException("Renda do fiador precisa ser positiva");
        }
    }

    @Override
    public Modalidade modalidade() {
        return Modalidade.FIANCA;
    }
}
