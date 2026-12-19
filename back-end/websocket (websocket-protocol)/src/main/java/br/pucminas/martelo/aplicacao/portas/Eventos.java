package br.pucminas.martelo.aplicacao.portas;

import java.util.List;
import java.util.UUID;

import br.pucminas.martelo.dominio.EventoLote;

public interface Eventos {

    void incluir(UUID loteId, EventoLote evento);

    /** In order, with sequences greater than {@code depoisDe}. */
    List<EventoLote> depoisDe(UUID loteId, long depoisDe, int limite);

    List<EventoLote> depoisDe(String leilao, int lote, long depoisDe, int limite);
}
