package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.AtendimentoChamado;

import java.util.List;

/** Shares the night of section 16.4 with the tests of other packages. */
public final class CalculadoraIndicadoresTestAccess {

    private CalculadoraIndicadoresTestAccess() {
    }

    public static List<AtendimentoChamado> noiteDeSexta() {
        return CalculadoraIndicadoresTest.NOITE_DE_SEXTA;
    }
}
