package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

/** Cash deposit. The 3-rent limit (RN-L06) is checked by {@link FabricaContrato}, which knows the rent. */
@ValueObject
public record Caucao(Dinheiro valor) implements Garantia {

    public Caucao {
        if (valor == null || !valor.ehPositivo()) throw new IllegalArgumentException("Caução precisa ser positiva");
    }

    @Override
    public Modalidade modalidade() {
        return Modalidade.CAUCAO;
    }
}
