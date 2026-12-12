package br.pucminas.navalha.modelo.dados;

import br.pucminas.navalha.modelo.entidades.Perfil;

/** What the panel sign-in needs to know about a user. */
public record CredencialPainel(String email, String senhaHash, long salaoId, Long profissionalId, Perfil perfil) {
}
