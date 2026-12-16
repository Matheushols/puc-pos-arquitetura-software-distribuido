package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.casosdeuso.contas.LinhaDespesa;
import br.pucminas.bloco.casosdeuso.contas.RespostaPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.contas.SaidaPrestacaoDeContas;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;

import java.io.PrintWriter;

import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.numero;

public class ApresentadorPrestacaoDeContasTexto extends ApresentadorTexto implements SaidaPrestacaoDeContas {

    public ApresentadorPrestacaoDeContasTexto(PrintWriter saida, PrintWriter erros) {
        super(saida, erros);
    }

    @Override
    public void apresentar(RespostaPrestacaoDeContas r) {
        saida.println(r.nomeDoCondominio() + " — prestação de contas de " + r.competencia().rotulo());
        saida.println();
        saida.println("  Despesas");
        for (LinhaDespesa d : r.despesas()) {
            valor(d.descricao(), d.valor());
        }
        valor("Despesas ordinárias", r.despesasOrdinarias());
        saida.println();
        saida.println("  Fundo de reserva e rateio");
        valor("Fundo de reserva (" + r.percentualFundo().stripTrailingZeros().toPlainString() + "%)",
                r.fundoReserva());
        valor("Sobra do arredondamento", r.sobraParaFundo());
        valor("Crédito ao fundo", r.creditoAoFundo());
        valor("Total rateado", r.totalRateado());
        valor("Soma das cotas", r.totalDasCotas());
        saida.println();
        saida.println("  Arrecadação");
        saida.printf("  %s  %12d%n", rotulo("Cobranças emitidas"), r.cobrancasEmitidas());
        saida.printf("  %s  %12d%n", rotulo("Cobranças pagas"), r.cobrancasPagas());
        valor("Arrecadado", r.arrecadado());
        valor("Encargos recebidos", r.encargosRecebidos());
        valor("Em aberto", r.emAberto());
        sucesso();
    }

    @Override
    public void competenciaNaoFechada(Competencia competencia) {
        falha(ERRO, "A competência " + competencia.rotulo() + " ainda não foi fechada");
    }

    private void valor(String texto, Dinheiro valor) {
        saida.printf("  %s  R$ %9s%n", rotulo(texto), numero(valor));
    }
}
