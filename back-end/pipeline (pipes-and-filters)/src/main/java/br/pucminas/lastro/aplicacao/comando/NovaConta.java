package br.pucminas.lastro.aplicacao.comando;

import br.pucminas.lastro.dominio.LayoutCsv;

/** @param layoutCsv null when the account only imports OFX */
public record NovaConta(String apelido, String codigoBanco, String agencia, String numero, LayoutCsv layoutCsv) {
}
