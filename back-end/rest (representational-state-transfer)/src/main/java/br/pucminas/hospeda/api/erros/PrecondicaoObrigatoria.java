package br.pucminas.hospeda.api.erros;

/** Section 9.5: a PATCH without If-Match would overwrite changes it never saw. */
public class PrecondicaoObrigatoria extends RuntimeException {

    public PrecondicaoObrigatoria() {
        super("Envie o cabeçalho If-Match com o ETag da última leitura da reserva.");
    }
}
