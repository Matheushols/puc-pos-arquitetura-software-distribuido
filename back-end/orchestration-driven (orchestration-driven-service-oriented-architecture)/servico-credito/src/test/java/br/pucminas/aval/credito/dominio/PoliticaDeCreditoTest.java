package br.pucminas.aval.credito.dominio;

import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.NivelRisco;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoPolitica;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PoliticaDeCreditoTest {

    private static DecisaoPolitica decidir(String valor, int prazo, String renda, ResultadoBiro biro, NivelRisco risco) {
        return PoliticaDeCredito.decidir(new EntradaPolitica(UUID.randomUUID(), new BigDecimal(valor), prazo,
                new BigDecimal(renda), biro, risco));
    }

    private static ResultadoBiro score(int score) {
        return new ResultadoBiro(true, score, false);
    }

    @Test
    void lucasVaiParaAnaliseManualComATaxaDaFaixa() {
        DecisaoPolitica decisao = decidir("10000", 12, "4200", score(660), NivelRisco.NORMAL);
        assertThat(decisao.resultado()).isEqualTo(ResultadoPolitica.MANUAL);
        assertThat(decisao.taxaMensal()).isEqualByComparingTo("0.0349");
        assertThat(decisao.valorMaximo()).isEqualByComparingTo("10000.00");
        assertThat(decisao.motivos()).containsExactly("Valor maior que 2 vezes a renda");
        assertThat(decisao.versaoPolitica()).isEqualTo(PoliticaDeCredito.VERSAO);
    }

    @Test
    void t04ParcelaAcimaDe30PorCentoRecalculaOMaiorValor() {
        DecisaoPolitica decisao = decidir("10000", 12, "2500", score(660), NivelRisco.NORMAL);
        BigDecimal maximo = decisao.valorMaximo();
        assertThat(maximo).isEqualByComparingTo("7251.81");
        assertThat(parcela(maximo)).isLessThanOrEqualTo(new BigDecimal("750.00"));
        assertThat(parcela(maximo.add(new BigDecimal("0.01")))).isGreaterThan(new BigDecimal("750.00"));
        assertThat(decisao.motivos()).contains("Valor reduzido para 7251.81: parcela limitada a 30% da renda");
    }

    @Test
    void reducaoPelaRendaSozinhaNaoMandaParaAnalise() {
        DecisaoPolitica decisao = decidir("5000", 6, "2600", score(660), NivelRisco.NORMAL);
        assertThat(decisao.resultado()).isEqualTo(ResultadoPolitica.APROVAR);
        assertThat(decisao.valorMaximo()).isLessThan(new BigDecimal("5000"));
    }

    @Test
    void t05Score499RecusaSemAnaliseManual() {
        DecisaoPolitica decisao = decidir("10000", 12, "4200", score(499), NivelRisco.NORMAL);
        assertThat(decisao.resultado()).isEqualTo(ResultadoPolitica.RECUSAR);
        assertThat(decisao.taxaMensal()).isNull();
    }

    @Test
    void t06Score660DentroDaRendaAprovaAutomaticamente() {
        DecisaoPolitica decisao = decidir("8000", 12, "4200", score(660), NivelRisco.NORMAL);
        assertThat(decisao.resultado()).isEqualTo(ResultadoPolitica.APROVAR);
        assertThat(decisao.valorMaximo()).isEqualByComparingTo("8000.00");
    }

    @Test
    void t07ValorMaiorQueDuasVezesARendaVaiParaAnalise() {
        assertThat(decidir("8400.01", 24, "4200", score(820), NivelRisco.NORMAL).resultado())
                .isEqualTo(ResultadoPolitica.MANUAL);
        assertThat(decidir("8400.00", 24, "4200", score(820), NivelRisco.NORMAL).resultado())
                .isEqualTo(ResultadoPolitica.APROVAR);
    }

    @Test
    void t08AltoRiscoRecusaEAtencaoVaiParaAnalise() {
        assertThat(decidir("5000", 12, "4200", score(820), NivelRisco.ALTO_RISCO).resultado())
                .isEqualTo(ResultadoPolitica.RECUSAR);
        assertThat(decidir("5000", 12, "4200", score(820), NivelRisco.ATENCAO).resultado())
                .isEqualTo(ResultadoPolitica.MANUAL);
    }

    @Test
    void restricaoAtivaRecusa() {
        DecisaoPolitica decisao = decidir("5000", 12, "4200", new ResultadoBiro(true, 700, true), NivelRisco.NORMAL);
        assertThat(decisao.resultado()).isEqualTo(ResultadoPolitica.RECUSAR);
        assertThat(decisao.motivos()).containsExactly("CPF com restrição ativa no birô");
    }

    @Test
    void t19BiroIndisponivelVaiParaAnaliseNaFaixaMaisConservadora() {
        DecisaoPolitica decisao = decidir("5000", 12, "4200", ResultadoBiro.indisponivel(), NivelRisco.NORMAL);
        assertThat(decisao.resultado()).isEqualTo(ResultadoPolitica.MANUAL);
        assertThat(decisao.motivos()).containsExactly("Birô indisponível");
        assertThat(decisao.taxaMensal()).isEqualByComparingTo("0.0499");
    }

    @Test
    void faixasDeScore() {
        assertThat(PoliticaDeCredito.taxaDaFaixa(500)).isEqualByComparingTo("0.0499");
        assertThat(PoliticaDeCredito.taxaDaFaixa(649)).isEqualByComparingTo("0.0499");
        assertThat(PoliticaDeCredito.taxaDaFaixa(650)).isEqualByComparingTo("0.0349");
        assertThat(PoliticaDeCredito.taxaDaFaixa(799)).isEqualByComparingTo("0.0349");
        assertThat(PoliticaDeCredito.taxaDaFaixa(800)).isEqualByComparingTo("0.0249");
    }

    @Test
    void rendaQueNaoPagaNemOValorMinimoRecusa() {
        DecisaoPolitica decisao = decidir("5000", 6, "500", score(700), NivelRisco.NORMAL);
        assertThat(decisao.resultado()).isEqualTo(ResultadoPolitica.RECUSAR);
    }

    private static BigDecimal parcela(BigDecimal valor) {
        MathContext mc = MathContext.DECIMAL128;
        BigDecimal i = new BigDecimal("0.0349");
        BigDecimal fator = i.divide(BigDecimal.ONE.subtract(BigDecimal.ONE.divide(BigDecimal.ONE.add(i).pow(12, mc), mc)), mc);
        return valor.multiply(fator, mc).setScale(2, RoundingMode.HALF_UP);
    }
}
