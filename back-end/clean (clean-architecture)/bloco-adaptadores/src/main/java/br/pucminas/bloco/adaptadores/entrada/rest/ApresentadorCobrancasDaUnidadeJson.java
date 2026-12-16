package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cobranca.LinhaCobrancaDaUnidade;
import br.pucminas.bloco.casosdeuso.cobranca.RespostaCobrancasDaUnidade;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaCobrancasDaUnidade;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class ApresentadorCobrancasDaUnidadeJson extends ApresentadorJson implements SaidaCobrancasDaUnidade {

    record ItemJson(String descricao, BigDecimal valor) {
    }

    record CobrancaJson(String id, String competencia, BigDecimal cota, List<ItemJson> adicionais, BigDecimal total,
                        LocalDate vencimento, String status, BigDecimal devidoHoje, String nossoNumero,
                        String linhaDigitavel, LocalDate pagoEm, BigDecimal valorPago, BigDecimal multa,
                        BigDecimal juros) {
    }

    record CobrancasJson(String id, String unidade, List<CobrancaJson> cobrancas) {
    }

    @Override
    public void apresentar(RespostaCobrancasDaUnidade r) {
        responder(HttpStatus.OK, new CobrancasJson(r.id().toString(), r.unidade(),
                r.cobrancas().stream().map(ApresentadorCobrancasDaUnidadeJson::cobranca).toList()));
    }

    private static CobrancaJson cobranca(LinhaCobrancaDaUnidade c) {
        return new CobrancaJson(c.id().toString(), c.competencia().toString(), valor(c.cota()),
                c.adicionais().stream().map(i -> new ItemJson(i.descricao(), valor(i.valor()))).toList(),
                valor(c.total()), c.vencimento(), c.status().name(), valor(c.devidoHoje()), c.nossoNumero(),
                c.linhaDigitavel(), c.pagoEm(), valor(c.valorPago()), valor(c.multa()), valor(c.juros()));
    }
}
