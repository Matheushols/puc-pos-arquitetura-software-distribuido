package br.pucminas.balcao.catalogo.busca;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Produto(String sku, String nome, String principioAtivo, String marca, ClasseDispensacao classe,
                      BigDecimal preco) {

    public Produto {
        preco = preco.setScale(2, RoundingMode.UNNECESSARY);
    }

    public boolean isVendivelPeloApp() {
        return classe.vendivelPeloApp();
    }

    public boolean isExigeReceita() {
        return classe.exigeReceita();
    }
}
