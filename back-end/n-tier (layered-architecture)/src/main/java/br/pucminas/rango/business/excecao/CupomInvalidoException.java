package br.pucminas.rango.business.excecao;

public class CupomInvalidoException extends RegraNegocioException {

    public CupomInvalidoException(String codigo, String motivo) {
        super("O cupom %s não pode ser usado: %s.".formatted(codigo, motivo));
    }
}
