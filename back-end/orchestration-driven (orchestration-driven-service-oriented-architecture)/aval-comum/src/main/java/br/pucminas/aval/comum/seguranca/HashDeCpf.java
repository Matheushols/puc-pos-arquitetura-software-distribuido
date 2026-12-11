package br.pucminas.aval.comum.seguranca;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

/**
 * Keyed hash of a CPF: lets a service find "the same CPF" (RN02, the analyst's own request) without storing it.
 * A plain SHA-256 would not do: there are only a billion CPFs, and they can all be hashed in minutes.
 */
public final class HashDeCpf {

    private final SecretKeySpec chave;

    public HashDeCpf(String segredo) {
        if (segredo == null || segredo.length() < 16) {
            throw new IllegalArgumentException("O segredo do hash do CPF precisa ter pelo menos 16 caracteres.");
        }
        this.chave = new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String de(String cpf) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chave);
            return HexFormat.of().formatHex(mac.doFinal(Cpf.normalizar(cpf).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível", e);
        }
    }
}
