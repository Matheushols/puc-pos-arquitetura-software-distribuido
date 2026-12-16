package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.contas.RespostaPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.contas.SaidaPrestacaoDeContas;
import br.pucminas.bloco.entidades.Competencia;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

public class ApresentadorPrestacaoDeContasJson extends ApresentadorJson implements SaidaPrestacaoDeContas {

    record DespesaJson(String categoria, String descricao, BigDecimal valor) {
    }

    record ArrecadacaoJson(int cobrancasEmitidas, int cobrancasPagas, BigDecimal arrecadado,
                           BigDecimal encargosRecebidos, BigDecimal emAberto) {
    }

    record PrestacaoJson(String condominio, String competencia, List<DespesaJson> despesas,
                         BigDecimal despesasOrdinarias, BigDecimal percentualFundo, BigDecimal fundoReserva,
                         BigDecimal sobraParaFundo, BigDecimal creditoAoFundo, BigDecimal totalRateado,
                         BigDecimal totalDasCotas, ArrecadacaoJson arrecadacao) {
    }

    @Override
    public void apresentar(RespostaPrestacaoDeContas r) {
        responder(HttpStatus.OK, new PrestacaoJson(r.nomeDoCondominio(), r.competencia().toString(),
                r.despesas().stream().map(d -> new DespesaJson(d.categoria().name(), d.descricao(), valor(d.valor())))
                        .toList(),
                valor(r.despesasOrdinarias()), r.percentualFundo(), valor(r.fundoReserva()),
                valor(r.sobraParaFundo()), valor(r.creditoAoFundo()), valor(r.totalRateado()),
                valor(r.totalDasCotas()), new ArrecadacaoJson(r.cobrancasEmitidas(), r.cobrancasPagas(),
                valor(r.arrecadado()), valor(r.encargosRecebidos()), valor(r.emAberto()))));
    }

    @Override
    public void competenciaNaoFechada(Competencia competencia) {
        problema(HttpStatus.CONFLICT, "competencia-nao-fechada",
                "A competência " + competencia.rotulo() + " ainda não foi fechada");
    }
}
