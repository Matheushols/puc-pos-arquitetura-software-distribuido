package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.casosdeuso.cobranca.LinhaCobranca;
import br.pucminas.bloco.casosdeuso.cobranca.RespostaEmissao;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaEmissao;
import br.pucminas.bloco.entidades.Competencia;

import java.io.PrintWriter;

import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.data;
import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.moeda;
import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.numero;

public class ApresentadorEmissaoTexto extends ApresentadorTexto implements SaidaEmissao {

    public ApresentadorEmissaoTexto(PrintWriter saida, PrintWriter erros) {
        super(saida, erros);
    }

    @Override
    public void apresentar(RespostaEmissao r) {
        saida.println(r.nomeDoCondominio() + " — cobranças de " + r.competencia().rotulo() + " EMITIDAS");
        saida.println();
        saida.printf("  %d boletos com vencimento em %s, total %s%n", r.cobrancas().size(), data(r.vencimento()),
                moeda(r.total()));
        saida.println();
        saida.println("  Unidade   Cota          Adicionais    Total         Nosso número");
        for (LinhaCobranca c : r.cobrancas()) {
            saida.printf("  %-8s  R$ %9s  R$ %9s  R$ %9s  %s%n", c.unidade(), numero(c.cota()),
                    numero(c.adicionais()), numero(c.total()), c.nossoNumero());
        }
        sucesso();
    }

    @Override
    public void competenciaNaoFechada(Competencia competencia) {
        falha(ERRO, "Feche a competência " + competencia.rotulo() + " antes de emitir as cobranças");
    }

    @Override
    public void cobrancasJaEmitidas(Competencia competencia) {
        falha(JA_FEITO, "As cobranças de " + competencia.rotulo() + " já foram emitidas");
    }
}
