package br.pucminas.bloco.casosdeuso.portas;

/** "Do this in a transaction", without knowing Spring or JDBC (section 7.3). */
@FunctionalInterface
public interface UnidadeDeTrabalho {

    void executar(Runnable acao);

    /** For tests and in-memory runs: no transaction at all. */
    static UnidadeDeTrabalho direta() {
        return Runnable::run;
    }
}
