package br.pucminas.plantao.modelo.dados;

import java.time.LocalDate;

/** RF01: what the reception types. CPF and CNS are optional: an unidentified patient is still received. */
public record DadosChegada(String nome, String nomeSocial, LocalDate nascimento, String cpf, String cns) {
}
