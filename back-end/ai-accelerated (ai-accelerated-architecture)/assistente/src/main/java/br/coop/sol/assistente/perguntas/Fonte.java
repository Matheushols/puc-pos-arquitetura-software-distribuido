package br.coop.sol.assistente.perguntas;

import br.coop.sol.assistente.indexacao.Trecho;

/** What [n] means in an answer. */
public record Fonte(int numero, String arquivo, String secao, String trecho) {

    public static Fonte de(int numero, Trecho trecho) {
        return new Fonte(numero, trecho.caminho(), trecho.secao(), trecho.texto());
    }
}
