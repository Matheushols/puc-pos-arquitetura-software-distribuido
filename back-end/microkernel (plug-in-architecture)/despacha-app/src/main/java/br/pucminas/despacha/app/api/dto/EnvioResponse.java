package br.pucminas.despacha.app.api.dto;

import br.pucminas.despacha.nucleo.dominio.StatusEnvio;

import java.math.BigDecimal;
import java.time.Instant;

/** Section 15.5. */
public record EnvioResponse(long id, long cotacaoId, String numeroPedidoLoja, String transportadora, String servico,
                            BigDecimal precoCobrado, String codigoRastreio, StatusEnvio status, String etiqueta,
                            Instant criadoEm, Instant canceladoEm) {
}
