package br.pucminas.bloco.casosdeuso.contas;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * RF09: where the money of a month came from and where it went. Only totals: no resident is named, so every
 * resident may see it.
 */
public record RespostaPrestacaoDeContas(
        String nomeDoCondominio,
        Competencia competencia,
        LocalDate data,
        List<LinhaDespesa> despesas,
        Dinheiro despesasOrdinarias,
        BigDecimal percentualFundo,
        Dinheiro fundoReserva,
        Dinheiro sobraParaFundo,
        Dinheiro totalRateado,
        Dinheiro totalDasCotas,
        int cobrancasEmitidas,
        int cobrancasPagas,
        Dinheiro arrecadado,
        Dinheiro encargosRecebidos,
        Dinheiro emAberto) {

    /** RN04: the fund gets its percentage plus the cents left over by the rounding. */
    public Dinheiro creditoAoFundo() {
        return fundoReserva.mais(sobraParaFundo);
    }
}
