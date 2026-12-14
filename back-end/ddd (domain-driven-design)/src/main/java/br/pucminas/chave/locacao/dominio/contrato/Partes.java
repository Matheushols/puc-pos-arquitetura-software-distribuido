package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.PessoaId;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;

@ValueObject
public record Partes(PessoaId proprietario, PessoaId inquilino) {

    public Partes {
        Objects.requireNonNull(proprietario, "proprietario");
        Objects.requireNonNull(inquilino, "inquilino");
    }

    public boolean inclui(PessoaId pessoa) {
        return proprietario.equals(pessoa) || inquilino.equals(pessoa);
    }
}
