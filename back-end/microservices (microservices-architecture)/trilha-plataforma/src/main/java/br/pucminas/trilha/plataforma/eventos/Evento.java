package br.pucminas.trilha.plataforma.eventos;

/**
 * The data of a fact that already happened. Each service writes its own event classes from contratos/eventos
 * (section 14): this interface only tells the chassis the topic, the partition key and the version.
 * The type name in the envelope is the simple name of the class, the same as in the contract.
 */
public interface Evento {

    /** Topic of the producing service (section 16.2). */
    String topico();

    /** Partition key: the main id (student, course or instructor), so the events of one id stay in order. */
    String chave();

    default int versao() {
        return 1;
    }
}
