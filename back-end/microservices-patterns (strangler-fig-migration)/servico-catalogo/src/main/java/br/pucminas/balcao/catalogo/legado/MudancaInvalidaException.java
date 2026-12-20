package br.pucminas.balcao.catalogo.legado;

/** The message will never be readable: it goes to the dead letter topic (section 19). */
public class MudancaInvalidaException extends RuntimeException {

    MudancaInvalidaException(Throwable causa) {
        super("Mudança do legado fora do formato.", causa);
    }
}
