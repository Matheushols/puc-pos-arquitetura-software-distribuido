package br.pucminas.chave.plataforma.webhooks;

import br.pucminas.chave.plataforma.PropriedadesDaPlataforma;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Section 20, forged webhooks: the providers sign the raw body with HMAC-SHA256 and the shared secret, in hex,
 * in the {@code X-Assinatura} header. A request without a valid signature never reaches the domain.
 */
@Component
public class VerificadorDeAssinatura {

    public static final String CABECALHO = "X-Assinatura";

    private final SecretKeySpec segredo;

    VerificadorDeAssinatura(PropriedadesDaPlataforma propriedades) {
        String webhookSecret = propriedades.webhookSecret();
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new IllegalStateException("WEBHOOK_SECRET não foi informado");
        }
        this.segredo = new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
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
