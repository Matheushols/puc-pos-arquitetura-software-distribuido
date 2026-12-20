package br.pucminas.balcao.estoque.comandos;

import java.util.UUID;

public record Reserva(UUID pedidoId, String sku, int lojaId, int quantidade) {
}
