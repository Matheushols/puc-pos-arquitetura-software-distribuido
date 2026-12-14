package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

/** RN-F03: penalty and interest of a late payment. */
@ValueObject
public record EncargosAtraso(Dinheiro multa, Dinheiro juros) {

    public static final EncargosAtraso NENHUM = new EncargosAtraso(Dinheiro.ZERO, Dinheiro.ZERO);

    public Dinheiro total() {
        return multa.mais(juros);
    }

    public boolean existem() {
        return total().ehPositivo();
    }
}
