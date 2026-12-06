package br.pucminas.lastro.pipeline.filtros;

/**
 * The only way out of the pipeline into the database. The persistence layer implements it, so
 * the filters never depend on JPA or Spring.
 */
public interface PortaGravacao {

    /**
     * Writes the entries, the quarantine and the metrics in a single transaction (RN21), settling
     * the bills reconciled automatically (RN22) unless someone settled them first (RN20).
     */
    void gravar(LoteImportacao lote);
}
