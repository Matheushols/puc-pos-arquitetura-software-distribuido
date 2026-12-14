package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.AnuncioId;
import org.jmolecules.ddd.annotation.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface Propostas {

    Optional<Proposta> porId(PropostaId id);

    /** RN-L03: the other proposals still being negotiated for the same ad. */
    List<PropostaId> emNegociacaoDoAnuncio(AnuncioId anuncioId);

    /** RN-L02: proposals whose last round is no longer valid. */
    List<PropostaId> comRodadaVencidaAte(Instant agora);

    void salvar(Proposta proposta);
}
