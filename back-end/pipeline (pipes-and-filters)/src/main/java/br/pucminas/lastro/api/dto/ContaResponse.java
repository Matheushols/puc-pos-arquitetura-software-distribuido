package br.pucminas.lastro.api.dto;

public record ContaResponse(long id, String apelido, String codigoBanco, String agencia, String numero,
                            LayoutCsvDto layoutCsv) {
}
