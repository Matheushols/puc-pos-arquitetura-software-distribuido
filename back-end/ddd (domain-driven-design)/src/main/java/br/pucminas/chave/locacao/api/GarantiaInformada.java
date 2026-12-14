package br.pucminas.chave.locacao.api;

import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.locacao.dominio.contrato.Caucao;
import br.pucminas.chave.locacao.dominio.contrato.Fianca;
import br.pucminas.chave.locacao.dominio.contrato.Garantia;
import br.pucminas.chave.locacao.dominio.contrato.Modalidade;
import br.pucminas.chave.locacao.dominio.contrato.SeguroFianca;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** The guarantee as it comes in the request: one kind, with the fields of that kind. */
record GarantiaInformada(@NotNull Modalidade modalidade, BigDecimal valor, String cpfFiador, BigDecimal rendaFiador,
                         String apolice, BigDecimal premioMensal) {

    Garantia paraDominio() {
        return switch (modalidade) {
            case CAUCAO -> new Caucao(dinheiro(valor, "valor"));
            case FIANCA -> new Fianca(new Cpf(cpfFiador), dinheiro(rendaFiador, "rendaFiador"));
            case SEGURO_FIANCA -> new SeguroFianca(apolice, dinheiro(premioMensal, "premioMensal"));
        };
    }

    private static Dinheiro dinheiro(BigDecimal valor, String campo) {
        if (valor == null) throw new IllegalArgumentException("Informe " + campo + " da garantia");
        return Dinheiro.de(valor);
    }
}
