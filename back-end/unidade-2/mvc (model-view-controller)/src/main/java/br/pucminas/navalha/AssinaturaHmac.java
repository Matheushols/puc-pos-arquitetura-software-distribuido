package br.pucminas.navalha;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Section 18: the HMAC-SHA256 signature of the PIX webhook, in the form {@code sha256=<hex>}. */
public final class AssinaturaHmac {

    private static final String ALGORITMO = "HmacSHA256";
    private static final String PREFIXO = "sha256=";

    private AssinaturaHmac() {
    }

    public static String assinar(String segredo, String corpo) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO);
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), ALGORITMO));
            return PREFIXO + HexFormat.of().formatHex(mac.doFinal(corpo.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível", e);
        }
    }

    /** Constant-time comparison, so the time of the answer does not reveal how much of the signature matched. */
    public static boolean confere(String segredo, String corpo, String assinatura) {
        if (assinatura == null) {
            return false;
        }
        byte[] esperada = assinar(segredo, corpo).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(esperada, assinatura.strip().getBytes(StandardCharsets.UTF_8));
    }
}
