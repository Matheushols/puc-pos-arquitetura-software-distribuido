package br.pucminas.rango.business.excecao;

public class ItemIndisponivelException extends RegraNegocioException {

    public ItemIndisponivelException(String item) {
        super("O item %s está esgotado.".formatted(item));
    }
}
