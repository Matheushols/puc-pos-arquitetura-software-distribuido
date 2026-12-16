package br.pucminas.hospeda.webhooks;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Section 17.9: {@code Hospeda-Assinatura: t=<epoch seconds>,v1=<HMAC-SHA256 of "t.body" in hex>}, with the
 * secret of the partner's subscription. The timestamp lets the partner refuse replays older than 5 minutes.
 */
public final class AssinadorHmac {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private AssinadorHmac() {
    }

    public static String assinar(String segredo, Instant momento, String corpo) {
        long t = momento.getEpochSecond();
        return "t=" + t + ",v1=" + hmac(segredo, t + "." + corpo);
    }

    public static String hmac(String segredo, String mensagem) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(mensagem.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A new subscription secret: 32 random bytes, shown to the partner only once. */
    public static String novoSegredo() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return "whsec_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
