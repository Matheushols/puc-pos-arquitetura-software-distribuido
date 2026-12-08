package br.pucminas.volta.entrada;

import java.util.regex.Pattern;

/**
 * Routes without an API key. The webhooks are authenticated by their HMAC signature in the service that owns the
 * secret (Compras for stores, Carteira for PIX); the OpenAPI documents describe the API and reach no data.
 */
final class RotasPublicas {

    private static final Pattern WEBHOOK_DE_LOJA = Pattern.compile("^/api/v1/lojas/[^/]+/webhook$");
    private static final String WEBHOOK_PIX = "/api/v1/pix/webhook";
    private static final String DOCUMENTACAO = "/documentacao/";

    private RotasPublicas() {
    }

    static boolean webhook(String caminho) {
        return WEBHOOK_DE_LOJA.matcher(caminho).matches() || WEBHOOK_PIX.equals(caminho);
    }

    static boolean publica(String caminho) {
        return webhook(caminho) || caminho.startsWith(DOCUMENTACAO);
    }
}
