package br.pucminas.pulso.matriculas.negocio.erros;

/** RN02: the student already has an enrollment in force (409). */
public class AlunoComMatriculaAtivaException extends RuntimeException {

    public AlunoComMatriculaAtivaException(String mensagem) {
        super(mensagem);
    }
}
