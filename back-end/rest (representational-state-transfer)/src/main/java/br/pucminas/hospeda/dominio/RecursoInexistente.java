package br.pucminas.hospeda.dominio;

/** Something that does not exist, or that the caller may not see: both answer the same (section 18). */
public class RecursoInexistente extends ExcecaoDeNegocio {

    public RecursoInexistente(String mensagem) {
        super(mensagem);
    }
}
