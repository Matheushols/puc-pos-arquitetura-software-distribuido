package br.pucminas.largada.pagamentos.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/** The notifications come from outside: only a body signed with the shared secret is accepted. */
@Component
public class AssinaturaDoWebhook {

    private final byte[] segredo;

    AssinaturaDoWebhook(@Value("${largada.webhook-segredo}") String segredo) {
        this.segredo = segredo.getBytes(StandardCharsets.UTF_8);
    }

    public boolean confere(byte[] corpo, String assinatura) {
        if (segredo.length == 0 || assinatura == null) {
            return false;
        }
        return MessageDigest.isEqual(assinar(corpo).getBytes(StandardCharsets.UTF_8),
                assinatura.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public String assinar(byte[] corpo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(corpo));
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
