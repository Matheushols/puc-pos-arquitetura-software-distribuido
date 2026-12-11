package br.pucminas.aval.entrada;

/**
 * Routes without an API key, and routes no key opens. The signature callback is authenticated by its HMAC in
 * Contratos, which also confirms the envelope with the provider; the OpenAPI documents describe the API and reach no
 * data. Internal routes are never forwarded.
 */
final class RotasPublicas {

    private static final String CALLBACK_DE_ASSINATURA = "/api/v1/assinaturas/callback";
    private static final String DOCUMENTACAO = "/documentacao/";

    private RotasPublicas() {
    }

    static boolean callback(String caminho) {
        return CALLBACK_DE_ASSINATURA.equals(caminho);
    }

    static boolean publica(String caminho) {
        return callback(caminho) || caminho.startsWith(DOCUMENTACAO);
    }

    static boolean interna(String caminho) {
        return caminho.startsWith("/interno") || caminho.contains("/interno/");
    }
}
