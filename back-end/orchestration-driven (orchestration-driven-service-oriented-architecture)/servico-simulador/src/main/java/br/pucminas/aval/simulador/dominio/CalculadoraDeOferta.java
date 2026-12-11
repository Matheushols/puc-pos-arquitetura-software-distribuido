package br.pucminas.aval.simulador.dominio;

import br.pucminas.aval.api.simulador.Oferta;
import br.pucminas.aval.api.simulador.ParametrosOferta;
import br.pucminas.aval.api.simulador.Parcela;
import br.pucminas.aval.api.simulador.Simulacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Instalment, schedule, IOF and CET of one amount (section 15.3). Rates come back as fractions with 4 places. */
public final class CalculadoraDeOferta {

    private CalculadoraDeOferta() {
    }

    public static Simulacao calcular(ParametrosOferta parametros) {
        BigDecimal valor = parametros.valor().setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxa = parametros.taxaMensal();
        List<Parcela> cronograma = TabelaPrice.cronograma(valor, taxa, parametros.prazoMeses(), parametros.dataLiberacao());

        BigDecimal iof = Iof.total(valor, cronograma);
        BigDecimal liberado = valor.subtract(iof);
        BigDecimal total = cronograma.stream().map(Parcela::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        double cetMensal = CustoEfetivoTotal.mensal(liberado.doubleValue(), cronograma);

        Oferta oferta = new Oferta(valor, taxa, taxaAnual(taxa), parametros.prazoMeses(),
                cronograma.getFirst().valor(), cronograma.getLast().valor(), iof, liberado, total, total.subtract(valor),
                fracao(cetMensal), fracao(CustoEfetivoTotal.anual(cetMensal)), parametros.dataLiberacao(), null);
        return new Simulacao(oferta, cronograma);
    }

    static BigDecimal taxaAnual(BigDecimal taxaMensal) {
        return fracao(CustoEfetivoTotal.anual(taxaMensal.doubleValue()));
    }

    private static BigDecimal fracao(double taxa) {
        return BigDecimal.valueOf(taxa).setScale(4, RoundingMode.HALF_UP);
    }
}
