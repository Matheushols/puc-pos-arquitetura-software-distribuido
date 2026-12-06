package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.TipoContato;

import java.util.List;

/** The aliases come back normalized, as the reconciler compares them. */
public record ContatoResponse(long id, String nome, TipoContato tipo, List<String> nomesNoExtrato) {
}
