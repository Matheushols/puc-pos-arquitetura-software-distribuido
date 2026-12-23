package br.coop.sol.assistente.indexacao;

/** A piece of a document small enough to be found, cited and read by the model. */
public record Trecho(String caminho, String documento, String secao, String texto) {

    /** The title goes along, because the text of a section alone rarely says what it is about. */
    public String comContexto() {
        return documento + " - " + secao + "\n" + texto;
    }
}
