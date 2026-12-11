package br.pucminas.aval.entrada;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("aval.entrada")
public record EntradaProperties(List<Cliente> clientes) {

    public record Cliente(String chave, TipoCliente tipo) {
    }
}
