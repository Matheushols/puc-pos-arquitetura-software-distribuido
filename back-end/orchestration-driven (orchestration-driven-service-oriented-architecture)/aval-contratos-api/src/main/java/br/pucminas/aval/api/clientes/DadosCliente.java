package br.pucminas.aval.api.clientes;

import java.time.LocalDate;

/** What the orchestrator sends to register or update a customer (step 1 of the flow). */
public record DadosCliente(String cpf, String nome, LocalDate nascimento, String email, String telefone) {
}
