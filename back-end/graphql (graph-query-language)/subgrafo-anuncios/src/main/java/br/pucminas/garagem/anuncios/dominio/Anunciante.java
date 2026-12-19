package br.pucminas.garagem.anuncios.dominio;

import java.util.UUID;

/** The seller behind a command, as stated by the verified token. The record itself belongs to another subgraph. */
public record Anunciante(UUID id, boolean lojista) {
}
