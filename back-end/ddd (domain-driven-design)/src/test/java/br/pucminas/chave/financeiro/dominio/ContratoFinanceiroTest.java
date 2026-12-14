package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.Dinheiro;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ContratoFinanceiroTest {

    @Test
    void t10PrimeiraCompetenciaCobraDezesseteDeTrintaEUmDias() {
        ContratoFinanceiro contrato = ContratoDoExemplo.projecao();

        assertThat(contrato.valorDa(Competencia.de("2027-01"))).isEqualTo(Dinheiro.de("1535.48"));
        assertThat(contrato.vencimentoDa(Competencia.de("2027-01"))).isEqualTo(LocalDate.of(2027, 2, 10));
        assertThat(contrato.valorDa(Competencia.de("2027-02"))).isEqualTo(Dinheiro.de("2800.00"));
    }

    @Test
    void reajusteValeDaCompetenciaSeguinteEmDiante() {
        ContratoFinanceiro contrato = ContratoDoExemplo.projecaoComReajusteESaida();

        assertThat(contrato.valorDa(Competencia.de("2028-01"))).isEqualTo(Dinheiro.de("2800.00"));
        assertThat(contrato.valorDa(Competencia.de("2028-02"))).isEqualTo(Dinheiro.de("2926.00"));
    }

    @Test
    void rnF02UltimaCompetenciaCobraAteODiaAnteriorADevolucao() {
        ContratoFinanceiro contrato = ContratoDoExemplo.projecaoComReajusteESaida();

        assertThat(contrato.valorDa(Competencia.de("2028-07"))).isEqualTo(Dinheiro.de("1321.42"));
        assertThat(contrato.competencias()).hasSize(19).last().isEqualTo(Competencia.de("2028-07"));
    }

    @Test
    void mesmoReajusteDuasVezesNaoDuplica() {
        ContratoFinanceiro contrato = ContratoDoExemplo.projecao();
        contrato.registrarReajuste(LocalDate.of(2028, 1, 15), Dinheiro.de("2926.00"));
        contrato.registrarReajuste(LocalDate.of(2028, 1, 15), Dinheiro.de("2926.00"));

        assertThat(contrato.alugueis()).hasSize(2);
    }
}
