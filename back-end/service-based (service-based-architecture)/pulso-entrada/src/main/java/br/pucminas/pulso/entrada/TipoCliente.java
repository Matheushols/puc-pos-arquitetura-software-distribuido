package br.pucminas.pulso.entrada;

import java.util.List;

/**
 * Section 17, Broken Access Control: in the MVP the API key says what kind of client calls,
 * and each kind only reaches the routes it needs.
 */
public enum TipoCliente {

    APP("/api/v1/aulas", "/api/v1/modalidades", "/api/v1/reservas", "/api/v1/mensalidades", "/api/v1/planos",
            "/api/v1/unidades"),
    PAINEL("/api/v1/"),
    CATRACA("/api/v1/acesso/verificacoes", "/api/v1/acesso/catracas/"),
    GATEWAY_PAGAMENTO("/api/v1/pagamentos/webhook");

    private final List<String> prefixosPermitidos;

    TipoCliente(String... prefixosPermitidos) {
        this.prefixosPermitidos = List.of(prefixosPermitidos);
    }

    public boolean permite(String caminho) {
        return prefixosPermitidos.stream().anyMatch(caminho::startsWith);
    }
}
