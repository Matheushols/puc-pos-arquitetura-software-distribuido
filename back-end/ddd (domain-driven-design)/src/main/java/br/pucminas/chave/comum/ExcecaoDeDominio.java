package br.pucminas.chave.comum;

/**
 * Section 19: a broken business rule, named in the ubiquitous language. The domain only says what kind of
 * failure it is; the api layer turns the kind into an HTTP status and the class name into the problem type.
 */
public abstract class ExcecaoDeDominio extends RuntimeException {

    public enum Natureza { REGRA_VIOLADA, CONFLITO, EXPIRADA, NAO_ENCONTRADA, PROIBIDA }

    private final Natureza natureza;

    protected ExcecaoDeDominio(Natureza natureza, String mensagem) {
        super(mensagem);
        this.natureza = natureza;
    }

    public Natureza natureza() {
        return natureza;
    }

    /** "ReajusteAntesDeUmAno" becomes "reajuste-antes-de-um-ano". */
    public String nomeDaRegra() {
        return getClass().getSimpleName().replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase();
    }
}
