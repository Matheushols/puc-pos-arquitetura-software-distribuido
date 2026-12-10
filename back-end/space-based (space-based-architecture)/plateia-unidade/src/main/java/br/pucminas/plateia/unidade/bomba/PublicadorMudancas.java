package br.pucminas.plateia.unidade.bomba;

import br.pucminas.plateia.modelo.Mudanca;

import java.util.List;

/** The data pump seen from a unit (section 9.4). The unit never writes to the database itself. */
public interface PublicadorMudancas {

    /** Asynchronous: the buyer's answer does not wait. Kept in memory while Kafka is away (section 16). */
    void publicar(List<Mudanca> mudancas);

    /** Synchronous, for confirmed sales: returns only after Kafka acknowledged every change (section 10.4). */
    void publicarAgora(List<Mudanca> mudancas);

    /** False when the in-memory buffer is full: new reservations get 503 until Kafka catches up. */
    boolean aceitaNovas();
}
