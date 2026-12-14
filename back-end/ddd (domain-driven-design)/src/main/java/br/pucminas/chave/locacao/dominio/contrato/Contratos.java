package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.jmolecules.ddd.annotation.Repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface Contratos {

    Optional<Contrato> porId(ContratoId id);

    boolean existeParaProposta(PropostaId propostaId);

    /** RN-L08: leases in force whose next review date is {@code data} or earlier. */
    List<ContratoId> vigentesComAniversarioAte(LocalDate data);

    List<ContratoId> aguardandoAssinaturaCriadosAntesDe(Instant limite);

    /** Leases in force that end on or before {@code data}. */
    List<ContratoId> vigentesComFimAte(LocalDate data);

    void salvar(Contrato contrato);
}
