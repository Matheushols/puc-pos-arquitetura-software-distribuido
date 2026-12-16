package br.pucminas.bloco.arquitetura.exemplos.adaptadores.entrada.rest;

import br.pucminas.bloco.adaptadores.saida.jdbc.RepositorioCobrancasJdbc;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;

/** T21, on purpose: a controller that skips the use case and goes straight to the JDBC repository. */
public class ControllerQueChamaJdbc {

    private final RepositorioCobrancasJdbc repositorio;

    public ControllerQueChamaJdbc(RepositorioCobrancasJdbc repositorio) {
        this.repositorio = repositorio;
    }

    public RepositorioCobrancas repositorio() {
        return repositorio;
    }
}
