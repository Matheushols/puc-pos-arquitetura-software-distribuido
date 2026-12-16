package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.fechamento.RespostaFechamento;
import br.pucminas.bloco.casosdeuso.fechamento.SaidaFechamento;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Razao;

/** Section 18.3: a presenter that only keeps what it received. */
public class SaidaFechamentoEspia implements SaidaFechamento {

    private RespostaFechamento resposta;
    private String falha;

    @Override
    public void apresentar(RespostaFechamento resposta) {
        this.resposta = resposta;
    }

    @Override
    public void competenciaJaFechada(Competencia competencia) {
        falha = "competenciaJaFechada " + competencia;
    }

    @Override
    public void competenciaAindaNaoComecou(Competencia competencia) {
        falha = "competenciaAindaNaoComecou " + competencia;
    }

    @Override
    public void fracoesInvalidas(Razao soma) {
        falha = "fracoesInvalidas " + soma;
    }

    @Override
    public void acessoNegado() {
        falha = "acessoNegado";
    }

    @Override
    public void naoEncontrado(String recurso) {
        falha = "naoEncontrado " + recurso;
    }

    public RespostaFechamento resposta() {
        if (resposta == null) throw new AssertionError("nada foi apresentado; falha: " + falha);
        return resposta;
    }

    public String falha() {
        return falha;
    }
}
