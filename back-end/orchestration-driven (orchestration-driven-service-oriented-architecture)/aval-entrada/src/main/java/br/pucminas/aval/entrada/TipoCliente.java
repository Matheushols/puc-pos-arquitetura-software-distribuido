package br.pucminas.aval.entrada;

import java.util.List;

/**
 * Section 17, Broken Access Control: the key says what kind of client calls. The app simulates, asks and follows
 * its requests and sends documents; only the analyst panel reaches the analysis queue, the decision and the audit
 * trail.
 */
public enum TipoCliente {

    APP("/api/v1/simulacoes", "/api/v1/solicitacoes", "/api/v1/clientes/"),
    PAINEL("/api/v1/");

    private final List<String> prefixosPermitidos;

    TipoCliente(String... prefixosPermitidos) {
        this.prefixosPermitidos = List.of(prefixosPermitidos);
    }

    public boolean permite(String caminho) {
        return prefixosPermitidos.stream().anyMatch(caminho::startsWith);
    }
}
