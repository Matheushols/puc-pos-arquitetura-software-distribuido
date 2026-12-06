package br.pucminas.despacha.spi;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request to create a shipment from a frozen quote option (RN17).
 *
 * @param numeroEnvio unique number the core reserved for this shipment, usable in the tracking code
 */
public record PedidoEnvio(long numeroEnvio, LocalDate data, String numeroPedidoLoja, String servico,
                          Modalidade modalidade, Local origem, Local destino, Pacote pacote, BigDecimal precoCobrado) {
}
