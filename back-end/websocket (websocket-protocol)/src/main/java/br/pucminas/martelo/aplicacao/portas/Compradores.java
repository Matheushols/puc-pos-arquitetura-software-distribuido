package br.pucminas.martelo.aplicacao.portas;

import java.util.Optional;
import java.util.UUID;

import br.pucminas.martelo.dominio.Comprador;

public interface Compradores {

    Optional<Comprador> porUsuario(UUID usuarioId);

    /** Creates the buyer of this user or updates their data. Returns the one in the database. */
    Comprador salvar(UUID usuarioId, String nome, String documento, String cidadeUf);
}
