package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.jmolecules.ddd.annotation.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface Analises {

    Optional<AnaliseInquilino> daProposta(PropostaId propostaId);

    /** Section 20: analyses whose income details must be erased. */
    List<PropostaId> comRendasDecididasAntesDe(Instant limite);

    void salvar(AnaliseInquilino analise);
}
