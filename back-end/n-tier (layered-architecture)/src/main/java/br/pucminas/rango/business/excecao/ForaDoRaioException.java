package br.pucminas.rango.business.excecao;

import java.math.BigDecimal;

public class ForaDoRaioException extends RegraNegocioException {

    public ForaDoRaioException(String restaurante, BigDecimal raioKm, BigDecimal distanciaKm) {
        super("O restaurante %s entrega até %s e o endereço está a %s."
                .formatted(restaurante, Formatos.km(raioKm), Formatos.km(distanciaKm)));
    }
}
