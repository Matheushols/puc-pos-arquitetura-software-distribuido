package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.dominio.StatusTitulo;
import br.pucminas.lastro.dominio.Sugestao;
import br.pucminas.lastro.dominio.Titulo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** An entry with its bill and suggestions, read inside the transaction (open-in-view is off). */
public record LancamentoDetalhado(Lancamento lancamento, TituloResumido titulo, List<SugestaoResumida> sugestoes) {

    static LancamentoDetalhado de(Lancamento lancamento) {
        TituloResumido titulo = lancamento.getTitulo() == null ? null : TituloResumido.de(lancamento.getTitulo());
        List<SugestaoResumida> sugestoes = lancamento.getSugestoes().stream().map(SugestaoResumida::de).toList();
        return new LancamentoDetalhado(lancamento, titulo, sugestoes);
    }

    public record TituloResumido(long id, String descricao, String contato, BigDecimal valor, LocalDate vencimento,
                                 StatusTitulo status, LocalDate dataPagamento) {

        static TituloResumido de(Titulo titulo) {
            return new TituloResumido(titulo.getId(), titulo.getDescricao(), titulo.getContato().getNome(),
                    titulo.getValor(), titulo.getVencimento(), titulo.getStatus(), titulo.getDataPagamento());
        }
    }

    public record SugestaoResumida(int posicao, int pontuacao, TituloResumido titulo) {

        static SugestaoResumida de(Sugestao sugestao) {
            return new SugestaoResumida(sugestao.getPosicao(), sugestao.getPontuacao(),
                    TituloResumido.de(sugestao.getTitulo()));
        }
    }
}
