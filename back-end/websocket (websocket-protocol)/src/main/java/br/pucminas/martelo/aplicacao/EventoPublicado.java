package br.pucminas.martelo.aplicacao;

import br.pucminas.martelo.dominio.EventoLote;

public record EventoPublicado(String leilao, int lote, EventoLote evento) {
}
