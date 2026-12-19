package br.pucminas.martelo.aplicacao.portas;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.pucminas.martelo.aplicacao.LanceRegistrado;
import br.pucminas.martelo.dominio.Lance;
import br.pucminas.martelo.dominio.ResultadoLance;

public interface Lances {

    void incluir(UUID loteId, Lance lance, ResultadoLance resultado);

    /** The same bid sent again after a drop (section 10.4). */
    Optional<LanceRegistrado> jaRegistrado(UUID loteId, UUID compradorId, String idCliente);

    List<LanceRegistrado> doLote(UUID loteId);
}
