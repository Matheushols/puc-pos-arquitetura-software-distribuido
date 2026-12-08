package br.pucminas.pulso.entrada;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Keys of the clients and the rate limit per key (section 17). */
@ConfigurationProperties("pulso.entrada")
public record EntradaProperties(int limitePorMinuto, List<Cliente> clientes) {

    /** A client of the API. Turnstile keys are bound to one turnstile, and so to its unit. */
    public record Cliente(String chave, TipoCliente tipo, String catraca) {
    }
}
