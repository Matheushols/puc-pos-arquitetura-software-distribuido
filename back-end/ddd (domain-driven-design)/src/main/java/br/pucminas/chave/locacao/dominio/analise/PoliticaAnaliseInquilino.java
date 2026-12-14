package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.jmolecules.ddd.annotation.Service;

import java.time.Instant;
import java.util.List;

/**
 * RN-L04, a domain service: the rule needs the agreed rent of the proposal and the incomes the analyst checked,
 * and belongs to neither alone. The income of the tenant, alone or added to that of one co-applicant, must be at
 * least {@code rendaMinimaEmAlugueis} rents.
 */
@Service
public class PoliticaAnaliseInquilino {

    private final int rendaMinimaEmAlugueis;

    public PoliticaAnaliseInquilino(int rendaMinimaEmAlugueis) {
        this.rendaMinimaEmAlugueis = rendaMinimaEmAlugueis;
    }

    public AnaliseInquilino analisar(PropostaId propostaId, Dinheiro aluguel, List<Renda> rendas, PessoaId analista,
                                     Instant agora) {
        if (rendas.stream().noneMatch(r -> r.titular() == TitularDaRenda.INQUILINO)) {
            throw new RendaDoInquilinoAusente();
        }
        if (rendas.stream().filter(r -> r.titular() == TitularDaRenda.CORRESPONSAVEL).count() > 1) {
            throw new CorresponsaveisDemais();
        }
        Dinheiro total = rendas.stream().map(Renda::valor).reduce(Dinheiro.ZERO, Dinheiro::mais);
        Dinheiro minimo = aluguel.vezes(rendaMinimaEmAlugueis);
        if (total.menorQue(minimo)) throw new RendaInsuficiente(total, minimo);
        return AnaliseInquilino.aprovada(propostaId, analista, aluguel, total, rendas, agora);
    }
}
