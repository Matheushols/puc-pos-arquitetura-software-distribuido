package br.pucminas.aval.orquestrador.fluxo.exemplo;

import java.time.LocalDate;

/** What the determinism rule must catch (T21): a replay days later would see another date. */
class FluxoComRelogioDoSistema {

    LocalDate dataDeLiberacao() {
        return LocalDate.now();
    }
}
