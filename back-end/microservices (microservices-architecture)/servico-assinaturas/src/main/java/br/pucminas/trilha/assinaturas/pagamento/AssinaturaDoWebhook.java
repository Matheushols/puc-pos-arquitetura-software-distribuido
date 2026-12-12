package br.pucminas.trilha.assinaturas.pagamento;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Section 19.2, Software and Data Integrity Failures: the gateway signs the body with HMAC-SHA256 and a shared secret.
 * A webhook without a valid signature is refused before anything is read.
 */
public final class AssinaturaDoWebhook {

    public static final String CABECALHO = "X-Assinatura-Pagamento";
    private static final String PREFIXO = "sha256=";

    private AssinaturaDoWebhook() {
    }

    public static String assinar(String segredo, String corpo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return PREFIXO + HexFormat.of().formatHex(mac.doFinal(corpo.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Constant-time comparison, so the time of the answer tells nothing about the expected signature. */
    public static boolean valida(String segredo, String corpo, String recebida) {
        if (recebida == null || corpo == null) {
            return false;
        }
        return MessageDigest.isEqual(assinar(segredo, corpo).getBytes(StandardCharsets.UTF_8),
                recebida.getBytes(StandardCharsets.UTF_8));
    }
}
