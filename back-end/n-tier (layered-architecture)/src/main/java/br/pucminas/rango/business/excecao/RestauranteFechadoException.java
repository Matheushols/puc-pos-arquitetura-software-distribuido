package br.pucminas.rango.business.excecao;

public class RestauranteFechadoException extends RegraNegocioException {

    public RestauranteFechadoException(String restaurante) {
        super("O restaurante %s está fechado agora.".formatted(restaurante));
    }
}
