package br.pucminas.rotaviva.ingestao.persistencia;

/** @param motoristaAtual zero when no driver is assigned */
public record Veiculo(int id, String placa, String descricao, long motoristaAtual, String certificadoCn) {
}
