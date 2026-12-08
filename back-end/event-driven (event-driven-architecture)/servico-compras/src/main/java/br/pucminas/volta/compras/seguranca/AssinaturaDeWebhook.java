package br.pucminas.volta.compras.seguranca;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Section 18: the store signs {@code <timestamp>.<body>} with HMAC-SHA256 and its own secret. The timestamp may be
 * at most 5 minutes away from now, so a captured webhook cannot be replayed later.
 */
public final class AssinaturaDeWebhook {

    public static final String CABECALHO_ASSINATURA = "X-Volta-Assinatura";
    public static final String CABECALHO_TIMESTAMP = "X-Volta-Timestamp";
    private static final String PREFIXO = "sha256=";

    private AssinaturaDeWebhook() {
    }

    public static String assinar(String segredo, long timestamp, String corpo) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] assinatura = hmac.doFinal((timestamp + "." + corpo).getBytes(StandardCharsets.UTF_8));
            return PREFIXO + HexFormat.of().formatHex(assinatura);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível.", e);
        }
    }

    public static boolean confere(String segredo, String timestamp, String assinatura, String corpo, Instant agora,
                                  Duration tolerancia) {
        if (timestamp == null || assinatura == null || corpo == null) {
            return false;
        }
        long segundos;
        try {
            segundos = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        if (Duration.between(Instant.ofEpochSecond(segundos), agora).abs().compareTo(tolerancia) > 0) {
            return false;
        }
        byte[] esperada = assinar(segredo, segundos, corpo).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(esperada, assinatura.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }
}
