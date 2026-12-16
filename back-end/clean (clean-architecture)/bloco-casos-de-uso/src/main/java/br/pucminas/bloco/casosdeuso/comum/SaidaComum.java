package br.pucminas.bloco.casosdeuso.comum;

/** Failures every use case can report to its presenter. */
public interface SaidaComum {

    /** The caller may not do this (section 17, Broken Access Control). */
    void acessoNegado();

    /** {@code recurso} describes what was not found: "condomínio ipe". */
    void naoEncontrado(String recurso);
}
