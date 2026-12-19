package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A car for sale. The license plate is not here: only its last digit leaves the database (RN04). */
public record Anuncio(
        UUID id,
        UUID vendedorId,
        String codigoFipe,
        String titulo,
        String marca,
        String modelo,
        BigDecimal preco,
        int ano,
        int quilometragem,
        Cambio cambio,
        String cidade,
        List<String> opcionais,
        int finalPlaca,
        StatusAnuncio status,
        int visualizacoes,
        Instant publicadoEm) {

    public Anuncio comPreco(BigDecimal novoPreco) {
        return new Anuncio(id, vendedorId, codigoFipe, titulo, marca, modelo, novoPreco, ano, quilometragem, cambio,
                cidade, opcionais, finalPlaca, status, visualizacoes, publicadoEm);
    }

    public Anuncio comStatus(StatusAnuncio novoStatus) {
        return new Anuncio(id, vendedorId, codigoFipe, titulo, marca, modelo, preco, ano, quilometragem, cambio,
                cidade, opcionais, finalPlaca, novoStatus, visualizacoes, publicadoEm);
    }
}
