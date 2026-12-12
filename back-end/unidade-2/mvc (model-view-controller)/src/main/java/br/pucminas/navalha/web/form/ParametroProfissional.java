package br.pucminas.navalha.web.form;

import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;

/** The {@code prof} parameter of the public routes: "qualquer" or the professional's id (RN05). */
public final class ParametroProfissional {

    public static final String QUALQUER = "qualquer";

    private ParametroProfissional() {
    }

    public static Long paraId(String prof) {
        if (prof == null || prof.isBlank() || QUALQUER.equals(prof)) {
            return null;
        }
        try {
            return Long.valueOf(prof);
        } catch (NumberFormatException e) {
            throw new RecursoNaoEncontradoException("Profissional");
        }
    }
}
