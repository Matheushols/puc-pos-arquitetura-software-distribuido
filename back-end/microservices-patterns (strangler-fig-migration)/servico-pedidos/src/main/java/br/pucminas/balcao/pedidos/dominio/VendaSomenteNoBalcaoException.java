package br.pucminas.balcao.pedidos.dominio;

import java.util.List;

public class VendaSomenteNoBalcaoException extends RuntimeException {

    private final List<String> skus;

    VendaSomenteNoBalcaoException(List<String> skus) {
        super("Produto de controle especial é vendido somente no balcão.");
        this.skus = skus;
    }

    public List<String> skus() {
        return skus;
    }
}
