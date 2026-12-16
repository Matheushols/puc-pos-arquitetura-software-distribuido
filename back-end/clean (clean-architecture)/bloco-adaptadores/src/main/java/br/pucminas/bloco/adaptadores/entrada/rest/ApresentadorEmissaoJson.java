package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cobranca.RespostaEmissao;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaEmissao;
import br.pucminas.bloco.entidades.Competencia;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class ApresentadorEmissaoJson extends ApresentadorJson implements SaidaEmissao {

    record CobrancaJson(String unidade, String id, BigDecimal cota, BigDecimal adicionais, BigDecimal total,
                        String nossoNumero, String linhaDigitavel) {
    }

    record EmissaoJson(String competencia, LocalDate vencimento, int quantidade, BigDecimal total,
                       List<CobrancaJson> cobrancas) {
    }

    @Override
    public void apresentar(RespostaEmissao r) {
        responder(HttpStatus.CREATED, new EmissaoJson(r.competencia().toString(), r.vencimento(),
                r.cobrancas().size(), valor(r.total()),
                r.cobrancas().stream().map(c -> new CobrancaJson(c.unidade(), c.id().toString(), valor(c.cota()),
                        valor(c.adicionais()), valor(c.total()), c.nossoNumero(), c.linhaDigitavel())).toList()));
    }

    @Override
    public void competenciaNaoFechada(Competencia competencia) {
        problema(HttpStatus.CONFLICT, "competencia-nao-fechada",
                "Feche a competência " + competencia.rotulo() + " antes de emitir as cobranças");
    }

    @Override
    public void cobrancasJaEmitidas(Competencia competencia) {
        problema(HttpStatus.CONFLICT, "cobrancas-ja-emitidas",
                "As cobranças da competência " + competencia.rotulo() + " já foram emitidas");
    }
}
