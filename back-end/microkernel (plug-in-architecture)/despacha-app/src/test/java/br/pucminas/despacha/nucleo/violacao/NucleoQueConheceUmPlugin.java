package br.pucminas.despacha.nucleo.violacao;

import br.pucminas.despacha.plugins.rotapostal.RotaPostalPlugin;

/** Deliberate violation, only in test sources: a "core" class that names a carrier (T28). */
public class NucleoQueConheceUmPlugin {

    public String transportadoraFavorita() {
        return new RotaPostalPlugin().descrever().nome();
    }
}
