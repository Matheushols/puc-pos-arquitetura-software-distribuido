package br.pucminas.chave.comum;

import org.jmolecules.ddd.annotation.ValueObject;

/** Street (with number and unit), neighbourhood and city. */
@ValueObject
public record Endereco(String logradouro, String bairro, String cidade) {

    public Endereco {
        logradouro = obrigatorio(logradouro, "logradouro");
        bairro = obrigatorio(bairro, "bairro");
        cidade = obrigatorio(cidade, "cidade");
    }

    private static String obrigatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) throw new IllegalArgumentException("Endereço sem " + campo);
        return valor.strip();
    }
}
