package br.pucminas.rango.business;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.ZoneId;

@ConfigurationProperties(prefix = "rango")
public record RangoProperties(ZoneId fusoHorario, Pedido pedido) {

    public record Pedido(int minutosParaConfirmacao, BigDecimal distanciaIsentaKm, int diasParaAvaliar) {
    }
}
