package br.pucminas.lastro.aplicacao.comando;

import br.pucminas.lastro.dominio.TipoContato;

import java.util.List;

public record NovoContato(String nome, TipoContato tipo, List<String> nomesNoExtrato) {
}
