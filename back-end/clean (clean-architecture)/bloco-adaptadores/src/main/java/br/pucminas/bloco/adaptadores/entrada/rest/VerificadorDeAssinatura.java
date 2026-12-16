package br.pucminas.bloco.adaptadores.entrada.rest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Section 17, forged webhook: the provider signs the raw body with HMAC-SHA256 and the shared secret, in hex, in
 * the {@code X-Assinatura} header. A request without a valid signature never reaches the use case.
 */
public class VerificadorDeAssinatura {

    public static final String CABECALHO = "X-Assinatura";

    private final SecretKeySpec segredo;

    public VerificadorDeAssinatura(String segredoCompartilhado) {
        if (segredoCompartilhado == null || segredoCompartilhado.isBlank()) {
            throw new IllegalStateException("WEBHOOK_SECRET não foi informado");
        }
        this.segredo = new SecretKeySpec(segredoCompartilhado.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String assinar(String corpo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(segredo);
            return HexFormat.of().formatHex(mac.doFinal(corpo.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Constant-time comparison, so the signature cannot be guessed byte by byte. */
    public boolean confere(String corpo, String assinatura) {
        if (assinatura == null) return false;
        return MessageDigest.isEqual(assinar(corpo).getBytes(StandardCharsets.UTF_8),
                assinatura.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }
}
