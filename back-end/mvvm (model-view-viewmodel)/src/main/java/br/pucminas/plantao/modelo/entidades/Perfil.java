package br.pucminas.plantao.modelo.entidades;

/** Section 15: the profiles that open each screen. */
public enum Perfil {
    RECEPCAO,
    ENFERMEIRO,
    MEDICO,
    COORDENADOR,
    TV;

    /** The authority name Spring Security compares in {@code @RolesAllowed}. */
    public String autoridade() {
        return "ROLE_" + name();
    }
}
