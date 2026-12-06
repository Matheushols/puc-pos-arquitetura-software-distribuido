package br.pucminas.despacha.nucleo.dominio;

import java.time.Instant;

/** A shipment created at the carrier from one frozen quote option (RN17). */
public record Envio(long id, long cotacaoId, OpcaoFrete opcao, String numeroPedidoLoja, String codigoRastreio,
                    String etiqueta, StatusEnvio status, Instant criadoEm, Instant canceladoEm) {

    public boolean cancelado() {
        return status == StatusEnvio.CANCELADO;
    }

    public Envio cancelar(Instant quando) {
        return new Envio(id, cotacaoId, opcao, numeroPedidoLoja, codigoRastreio, etiqueta, StatusEnvio.CANCELADO,
                criadoEm, quando);
    }
}
