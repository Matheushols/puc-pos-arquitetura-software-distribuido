package br.pucminas.despacha.nucleo.erros;

/** RN01: refused before any plugin is called (422). */
public class PacoteForaDosLimitesException extends RuntimeException {

    public PacoteForaDosLimitesException(String mensagem) {
        super(mensagem);
    }
}
