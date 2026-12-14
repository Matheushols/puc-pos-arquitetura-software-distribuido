package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.analise.AnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.AnaliseJaRealizada;
import br.pucminas.chave.locacao.dominio.analise.Analises;
import br.pucminas.chave.locacao.dominio.analise.PoliticaAnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.Renda;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import br.pucminas.chave.locacao.dominio.proposta.Propostas;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/** RF03: the analyst sends the incomes they checked; the domain policy decides. */
@Service
public class AnaliseDoInquilino {

    private final Propostas propostas;
    private final Analises analises;
    private final PoliticaAnaliseInquilino politica;
    private final Clock relogio;

    AnaliseDoInquilino(Propostas propostas, Analises analises, PoliticaAnaliseInquilino politica, Clock relogio) {
        this.propostas = propostas;
        this.analises = analises;
        this.politica = politica;
        this.relogio = relogio;
    }

    @Transactional
    public AnaliseInquilino analisar(PropostaId propostaId, PessoaId analista, List<Renda> rendas) {
        Proposta proposta = propostas.porId(propostaId).orElseThrow(() -> new NaoEncontrado("Proposta", propostaId));
        if (analises.daProposta(propostaId).isPresent()) throw new AnaliseJaRealizada();
        AnaliseInquilino analise = politica.analisar(propostaId, proposta.valorAcordado(), rendas, analista,
                relogio.instant());
        analises.salvar(analise);
        return analise;
    }

    @Transactional(readOnly = true)
    public AnaliseInquilino consultar(PropostaId propostaId) {
        return analises.daProposta(propostaId).orElseThrow(() -> new NaoEncontrado("Análise da proposta", propostaId));
    }
}
