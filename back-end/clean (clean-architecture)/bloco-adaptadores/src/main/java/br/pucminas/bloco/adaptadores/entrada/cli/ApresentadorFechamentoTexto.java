package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.casosdeuso.fechamento.LinhaCota;
import br.pucminas.bloco.casosdeuso.fechamento.RespostaFechamento;
import br.pucminas.bloco.casosdeuso.fechamento.SaidaFechamento;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.FracaoIdeal;
import br.pucminas.bloco.entidades.Razao;

import java.io.PrintWriter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.numero;

/**
 * Section 15.3: the closing as a table for the terminal. Units with the same fraction and quota are shown as one
 * line: the most common kind is "tipo", larger fractions are "cobertura".
 */
public class ApresentadorFechamentoTexto extends ApresentadorTexto implements SaidaFechamento {

    private record Grupo(FracaoIdeal fracao, Dinheiro valor, long quantidade) {
    }

    public ApresentadorFechamentoTexto(PrintWriter saida, PrintWriter erros) {
        super(saida, erros);
    }

    @Override
    public void apresentar(RespostaFechamento r) {
        saida.println(r.nomeDoCondominio() + " — competência " + r.competencia().rotulo() + " FECHADA");
        saida.println();
        saida.printf("  %s  R$ %9s%n", rotulo("Despesas ordinárias"), numero(r.despesasOrdinarias()));
        saida.printf("  %s  R$ %9s%n", rotulo("Fundo de reserva (" + r.percentualFundo().stripTrailingZeros()
                .toPlainString() + "%)"), numero(r.fundoReserva()));
        saida.printf("  %s  R$ %9s%n", rotulo("Total rateado"), numero(r.totalRateado()));
        saida.printf("  %s  R$ %9s%n", rotulo("Sobra creditada ao fundo"), numero(r.sobraParaFundo()));
        saida.println();
        saida.println("  Unidades           Fração   Cota");
        List<Grupo> grupos = agrupar(r.cotas());
        Razao comum = grupos.getFirst().fracao().razao();
        for (Grupo grupo : grupos) {
            saida.printf("  %2d × %-14s%-9sR$ %8s%n", grupo.quantidade(), tipo(grupo.fracao().razao(), comum),
                    grupo.fracao(), numero(grupo.valor()));
        }
        sucesso();
    }

    @Override
    public void competenciaJaFechada(Competencia competencia) {
        falha(JA_FEITO, "Competência " + competencia.rotulo() + " já está fechada");
    }

    @Override
    public void competenciaAindaNaoComecou(Competencia competencia) {
        falha(ERRO, "A competência " + competencia.rotulo() + " ainda não começou");
    }

    @Override
    public void fracoesInvalidas(Razao soma) {
        falha(ERRO, "As frações ideais das unidades somam " + soma + ", e precisam somar 1");
    }

    /** Most common kind first. */
    private static List<Grupo> agrupar(List<LinhaCota> cotas) {
        Map<String, List<LinhaCota>> porTipo = cotas.stream().collect(Collectors.groupingBy(
                c -> c.fracao() + " " + c.valor(), LinkedHashMap::new, Collectors.toList()));
        return porTipo.values().stream()
                .map(linhas -> new Grupo(linhas.getFirst().fracao(), linhas.getFirst().valor(), linhas.size()))
                .sorted(Comparator.comparingLong(Grupo::quantidade).reversed())
                .toList();
    }

    private static String tipo(Razao fracao, Razao comum) {
        if (fracao.equals(comum)) return "tipo";
        return maior(fracao, comum) ? "cobertura" : "unidade menor";
    }

    private static boolean maior(Razao a, Razao b) {
        return Math.multiplyExact(a.numerador(), b.denominador()) > Math.multiplyExact(b.numerador(), a.denominador());
    }
}
