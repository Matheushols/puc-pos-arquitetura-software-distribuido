package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * The approved analysis of the tenant of one proposal (RN-L04). Section 20: the income details are kept only for
 * 90 days after the decision; the result stays.
 */
@AggregateRoot
public class AnaliseInquilino {

    public static final Duration RETENCAO_DAS_RENDAS = Duration.ofDays(90);

    @Identity
    private final PropostaId propostaId;
    private final PessoaId analista;
    private final Dinheiro aluguel;
    private final Dinheiro rendaTotal;
    private List<Renda> rendas;
    private final Instant decididaEm;
    private final long versao;

    private AnaliseInquilino(PropostaId propostaId, PessoaId analista, Dinheiro aluguel, Dinheiro rendaTotal,
                             List<Renda> rendas, Instant decididaEm, long versao) {
        this.propostaId = propostaId;
        this.analista = analista;
        this.aluguel = aluguel;
        this.rendaTotal = rendaTotal;
        this.rendas = rendas == null ? null : List.copyOf(rendas);
        this.decididaEm = decididaEm;
        this.versao = versao;
    }

    static AnaliseInquilino aprovada(PropostaId propostaId, PessoaId analista, Dinheiro aluguel, Dinheiro rendaTotal,
                                     List<Renda> rendas, Instant agora) {
        return new AnaliseInquilino(propostaId, analista, aluguel, rendaTotal, rendas, agora, 0);
    }

    public static AnaliseInquilino reconstituir(PropostaId propostaId, PessoaId analista, Dinheiro aluguel,
                                                Dinheiro rendaTotal, List<Renda> rendas, Instant decididaEm,
                                                long versao) {
        return new AnaliseInquilino(propostaId, analista, aluguel, rendaTotal, rendas, decididaEm, versao);
    }

    /** Returns whether the income details were erased now. */
    public boolean apagarRendasSeVencidas(Instant agora) {
        if (rendas == null || agora.isBefore(decididaEm.plus(RETENCAO_DAS_RENDAS))) return false;
        rendas = null;
        return true;
    }

    public PropostaId propostaId() {
        return propostaId;
    }

    public PessoaId analista() {
        return analista;
    }

    public Dinheiro aluguel() {
        return aluguel;
    }

    public Dinheiro rendaTotal() {
        return rendaTotal;
    }

    /** Empty after the 90 days of retention. */
    public List<Renda> rendas() {
        return rendas == null ? List.of() : rendas;
    }

    public boolean rendasApagadas() {
        return rendas == null;
    }

    public Instant decididaEm() {
        return decididaEm;
    }

    public long versao() {
        return versao;
    }
}
