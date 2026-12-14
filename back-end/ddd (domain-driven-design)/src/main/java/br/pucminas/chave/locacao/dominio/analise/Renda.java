package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;

/** A proven monthly income. Personal data: stored encrypted and erased 90 days after the decision. */
@ValueObject
public record Renda(TitularDaRenda titular, Cpf cpf, Dinheiro valor) {

    public Renda {
        Objects.requireNonNull(titular, "titular");
        Objects.requireNonNull(cpf, "cpf");
        if (valor == null || !valor.ehPositivo()) throw new IllegalArgumentException("Renda precisa ser positiva");
    }
}
