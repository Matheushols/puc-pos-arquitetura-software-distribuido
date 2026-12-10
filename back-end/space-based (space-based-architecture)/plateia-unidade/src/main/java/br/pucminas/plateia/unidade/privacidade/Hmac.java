package br.pucminas.plateia.unidade.privacidade;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/** HMAC-SHA256 with one secret: CPF hash, admission tokens, QR codes and the payment webhook. */
public final class Hmac {

    private final SecretKeySpec chave;

    public Hmac(String segredo) {
        if (segredo == null || segredo.isBlank()) {
            throw new IllegalArgumentException("Segredo HMAC vazio");
        }
        this.chave = new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public byte[] assinar(String conteudo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chave);
            return mac.doFinal(conteudo.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC indisponível", e);
        }
    }

    public String assinarHex(String conteudo) {
        return HexFormat.of().formatHex(assinar(conteudo));
    }

    /** Constant time comparison, so a forger learns nothing from the response time. */
    public boolean confere(String conteudo, byte[] assinatura) {
        return MessageDigest.isEqual(assinar(conteudo), assinatura);
    }
}
