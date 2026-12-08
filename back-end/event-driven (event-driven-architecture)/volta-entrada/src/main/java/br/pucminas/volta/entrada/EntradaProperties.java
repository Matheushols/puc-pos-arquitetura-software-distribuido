package br.pucminas.volta.entrada;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * @param limitePorMinuto         per API key
 * @param limiteWebhooksPorMinuto shared by all public webhooks, on top of the per-store limit of Compras
 */
@ConfigurationProperties("volta.entrada")
public record EntradaProperties(int limitePorMinuto, int limiteWebhooksPorMinuto, List<Cliente> clientes) {

    public record Cliente(String chave, TipoCliente tipo) {
    }
}
