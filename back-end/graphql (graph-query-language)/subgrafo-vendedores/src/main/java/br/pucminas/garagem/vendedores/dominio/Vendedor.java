package br.pucminas.garagem.vendedores.dominio;

import java.util.UUID;

/** A seller. The phone is not here on purpose: reading it goes through {@link Vendedores#revelarTelefones}. */
public record Vendedor(UUID id, TipoVendedor tipo, String nome, String cidade) {
}
