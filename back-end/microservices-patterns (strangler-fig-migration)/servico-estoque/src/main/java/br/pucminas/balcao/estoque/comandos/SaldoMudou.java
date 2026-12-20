package br.pucminas.balcao.estoque.comandos;

/** The internal event of section 7.4: after the commit, it updates the query side. */
public record SaldoMudou(String sku, int lojaId, int disponivel, long versao) {
}
