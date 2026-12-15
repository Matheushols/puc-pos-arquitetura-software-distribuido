package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.Pessoas;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** The lease of section 18 as Financeiro receives it: ContratoAssinado, with 8% of administration fee. */
final class ContratoDoExemplo {

    private ContratoDoExemplo() {
    }

    static ContratoAssinado assinado() {
        return new ContratoAssinado(ContratoId.novo(), AnuncioId.novo(), Pessoas.ANTONIO, Pessoas.CARLA,
                LocalDate.of(2027, 1, 15), LocalDate.of(2029, 7, 14), Dinheiro.de("2800.00"), 10,
                BigDecimal.TEN, BigDecimal.ONE, "CAUCAO", Dinheiro.de("5600.00"),
                Instant.parse("2027-01-12T13:00:00Z"));
    }

    static ContratoFinanceiro projecao() {
        return ContratoFinanceiro.aPartirDe(assinado(), BigDecimal.valueOf(8));
    }

    /** Reviewed to 2.926,00 on 2028-01-15 and with the move-out on 2028-07-15, as in sections 18.6 and 18.8. */
    static ContratoFinanceiro projecaoComReajusteESaida() {
        ContratoFinanceiro contrato = projecao();
        contrato.registrarReajuste(LocalDate.of(2028, 1, 15), Dinheiro.de("2926.00"));
        contrato.registrarSaida(LocalDate.of(2028, 7, 15), Dinheiro.de("3511.20"));
        return contrato;
    }
}
