package br.pucminas.volta.entrada;

import java.util.List;

/**
 * Section 18, Broken Access Control: the key says what kind of client calls. The app reaches user routes and the
 * ranking; only the panel reaches stores, fraud analysis and the DLQ admin.
 */
public enum TipoCliente {

    APP("/api/v1/usuarios", "/api/v1/ranking/"),
    PAINEL("/api/v1/");

    private final List<String> prefixosPermitidos;

    TipoCliente(String... prefixosPermitidos) {
        this.prefixosPermitidos = List.of(prefixosPermitidos);
    }

    public boolean permite(String caminho) {
        return prefixosPermitidos.stream().anyMatch(caminho::startsWith);
    }
}
