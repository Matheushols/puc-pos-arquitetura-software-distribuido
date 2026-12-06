package br.pucminas.despacha.nucleo.dominio;

public record Loja(Long id, String nome, String cnpj, String cepOrigem) {

    public Loja comId(long novoId) {
        return new Loja(novoId, nome, cnpj, cepOrigem);
    }
}
