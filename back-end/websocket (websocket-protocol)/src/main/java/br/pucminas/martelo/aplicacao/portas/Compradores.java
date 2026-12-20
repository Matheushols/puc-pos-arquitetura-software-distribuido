package br.pucminas.martelo.aplicacao.portas;

import java.util.Optional;
import java.util.UUID;

import br.pucminas.martelo.dominio.Comprador;

public interface Compradores {

    Optional<Comprador> porUsuario(UUID usuarioId);

    /** Holds the buyer until the end of the transaction. Empty when there is no buyer or no document. */
    Optional<String> travarDocumento(UUID usuarioId);

    /** Creates the buyer of this user or updates their data. Returns the one in the database. */
    Comprador salvar(UUID usuarioId, String nome, String documento, String cidadeUf);
}
