package br.coop.sol.assistente.documentos;

import java.util.Arrays;
import java.util.Optional;

public enum Rotulo {

    IA_RASCUNHO("ia-rascunho"), IA_REVISADO("ia-revisado"), VERIFICADO("verificado");

    private final String texto;

    Rotulo(String texto) {
        this.texto = texto;
    }

    static Optional<Rotulo> doTexto(String texto) {
        return Arrays.stream(values()).filter(rotulo -> rotulo.texto.equals(texto.strip())).findFirst();
    }
}
