package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.Perfil;

import java.util.UUID;

/** Who is acting, for the audit trail and the call records. */
public record Operador(UUID id, String nome, Perfil perfil) {

    public static final Operador SISTEMA = new Operador(null, "Sistema", null);

    public boolean coordenador() {
        return perfil == Perfil.COORDENADOR;
    }
}
