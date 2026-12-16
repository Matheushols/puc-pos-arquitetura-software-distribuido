package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Rateio;

import java.time.Instant;
import java.util.Optional;

public interface RepositorioRateios {

    boolean existe(CondominioId condominio, Competencia competencia);

    Optional<Rateio> buscar(CondominioId condominio, Competencia competencia);

    /** Stores a closed month with its quotas. A month is closed only once (RN05). */
    void salvar(CondominioId condominio, Rateio rateio, Instant fechadoEm);

    /** Section 13.1: whether the charges of the month were already issued. */
    boolean cobrado(CondominioId condominio, Competencia competencia);

    void marcarCobrado(CondominioId condominio, Competencia competencia, Instant cobradoEm);
}
