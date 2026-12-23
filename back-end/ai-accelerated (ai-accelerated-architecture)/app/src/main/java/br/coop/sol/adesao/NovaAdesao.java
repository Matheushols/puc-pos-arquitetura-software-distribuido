package br.coop.sol.adesao;

import java.util.List;

public record NovaAdesao(String nome, Cpf cpf, List<Unidade> unidades) {
}
