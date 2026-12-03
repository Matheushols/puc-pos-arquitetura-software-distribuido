package br.pucminas.rango.business;

import br.pucminas.rango.model.ItemCardapio;

import java.util.List;

public record SecaoCardapio(String categoria, List<ItemCardapio> itens) {
}
