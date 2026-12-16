package br.pucminas.bloco.casosdeuso.fechamento;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Cota;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.Rateio;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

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

    public static RespostaFechamento de(Condominio condominio, Rateio rateio, List<Unidade> unidades) {
        Map<UnidadeId, Unidade> porId = unidades.stream()
                .collect(Collectors.toMap(Unidade::id, Function.identity()));
        List<LinhaCota> cotas = rateio.cotas().stream().map(cota -> linha(cota, porId.get(cota.unidade()))).toList();
        return new RespostaFechamento(condominio.id(), condominio.nome(), rateio.competencia(),
                rateio.despesasOrdinarias(), condominio.politicaFundo().percentual(), rateio.fundoReserva(),
                rateio.total(), rateio.sobraParaFundo(), cotas);
    }

    private static LinhaCota linha(Cota cota, Unidade unidade) {
        return new LinhaCota(unidade.identificacao(), unidade.fracao(), cota.valor());
    }

    public Dinheiro cotaDe(String unidade) {
        return cotas.stream().filter(c -> c.unidade().equals(unidade)).findFirst()
                .map(LinhaCota::valor).orElseThrow();
    }
}
