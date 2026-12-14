package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

import java.time.LocalDate;
import java.util.List;

/** RN-F05: deposit plus earnings minus debts; what is left goes back, what is missing is charged. */
@ValueObject
public record AcertoCaucao(Dinheiro depositado, Dinheiro rendimentos, List<Debito> debitos, LocalDate data) {

    public AcertoCaucao {
        debitos = List.copyOf(debitos);
    }

    public Dinheiro totalDebitos() {
        return debitos.stream().map(Debito::valor).reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    public Dinheiro saldo() {
        return depositado.mais(rendimentos).menos(totalDebitos());
    }

    public Dinheiro aDevolver() {
        return saldo().ehPositivo() ? saldo() : Dinheiro.ZERO;
    }

    public Dinheiro aCobrar() {
        return saldo().ehNegativo() ? saldo().absoluto() : Dinheiro.ZERO;
    }
}
