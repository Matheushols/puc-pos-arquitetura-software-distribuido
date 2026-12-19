package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;
import java.util.List;

/** What the seller fills in to publish. */
public record NovoAnuncio(
        String titulo,
        String marca,
        String modelo,
        String codigoFipe,
        BigDecimal preco,
        int ano,
        int quilometragem,
        Cambio cambio,
        String cidade,
        String placa,
        List<String> opcionais,
        List<String> fotos) {
}
