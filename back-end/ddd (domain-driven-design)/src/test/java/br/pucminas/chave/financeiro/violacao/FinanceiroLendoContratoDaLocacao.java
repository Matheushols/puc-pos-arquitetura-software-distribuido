package br.pucminas.chave.financeiro.violacao;

import br.pucminas.chave.locacao.dominio.contrato.Contrato;

/**
 * T21 fixture, never used by the application: Financeiro reaching into the Contrato aggregate of Locação instead of
 * its own projection. {@code ModulosComViolacaoTest} proves the verification catches it.
 */
class FinanceiroLendoContratoDaLocacao {

    String aluguelDoContrato(Contrato contrato) {
        return contrato.aluguelVigente().formatado();
    }
}
