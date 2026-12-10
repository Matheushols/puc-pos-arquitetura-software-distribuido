package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.unidade.erro.Erros;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Headers shared by the controllers. */
final class Cabecalhos {

    static final String IDEMPOTENCIA = "Idempotency-Key";
    static final String DISPOSITIVO = "X-Dispositivo";
    static final String CHAVE_PRODUTORA = "X-Chave-Produtora";
    static final String ASSINATURA = "X-Assinatura";

    private Cabecalhos() {
    }

    static String bearer(String autorizacao) {
        if (autorizacao == null || !autorizacao.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        return autorizacao.substring(7).trim();
    }

    /** The producer's endpoints (register a show, change the admission pace) need the producer key. */
    static void exigirProdutora(String recebida, String esperada) {
        boolean confere = recebida != null && MessageDigest.isEqual(
                recebida.getBytes(StandardCharsets.UTF_8), esperada.getBytes(StandardCharsets.UTF_8));
        if (!confere) {
            throw Erros.naoAutorizado("Envie a chave da produtora no cabeçalho " + CHAVE_PRODUTORA + ".");
        }
    }
}
