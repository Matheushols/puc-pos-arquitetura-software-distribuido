package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

/** Rent guarantee insurance, paid monthly by the tenant to the insurer. */
@ValueObject
public record SeguroFianca(String apolice, Dinheiro premioMensal) implements Garantia {

    public SeguroFianca {
        if (apolice == null || apolice.isBlank()) throw new IllegalArgumentException("Informe a apólice");
        if (premioMensal == null || !premioMensal.ehPositivo()) {
            throw new IllegalArgumentException("Prêmio precisa ser positivo");
        }
    }

    @Override
    public Modalidade modalidade() {
        return Modalidade.SEGURO_FIANCA;
    }
}
