package br.pucminas.bloco.casosdeuso.fechamento;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Dinheiro;

import java.math.BigDecimal;
import java.util.List;

/**
 * Section 8.3: what crosses the boundary after closing a month. Only identifiers and values: if {@code Rateio}
 * changes inside, this model and the adapters stay the same.
 */
public record RespostaFechamento(
        CondominioId condominio,
        String nomeDoCondominio,
        Competencia competencia,
        Dinheiro despesasOrdinarias,
        BigDecimal percentualFundo,
        Dinheiro fundoReserva,
        Dinheiro totalRateado,
        Dinheiro sobraParaFundo,
        List<LinhaCota> cotas) {

    public Dinheiro cotaDe(String unidade) {
        return cotas.stream().filter(c -> c.unidade().equals(unidade)).findFirst()
                .map(LinhaCota::valor).orElseThrow();
    }
}
