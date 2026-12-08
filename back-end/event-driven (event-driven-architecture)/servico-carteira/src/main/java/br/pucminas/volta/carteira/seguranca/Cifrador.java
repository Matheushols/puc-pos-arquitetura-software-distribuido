package br.pucminas.volta.carteira.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Section 18: e-mail and PIX key are stored with AES-256-GCM. The e-mail also gets a keyed fingerprint (HMAC-SHA256)
 * so it can stay unique without being stored in clear.
 */
@Component
public class Cifrador {

    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int BYTES_IV = 12;
    private static final int BITS_TAG = 128;

    private final SecretKeySpec chave;
    private final SecureRandom aleatorio = new SecureRandom();

    public Cifrador(@Value("${volta.cifragem.chave}") String chaveBase64) {
        byte[] bytes = Base64.getDecoder().decode(chaveBase64);
        if (bytes.length != 32) {
            throw new IllegalArgumentException("volta.cifragem.chave precisa ter 32 bytes em base64.");
        }
        this.chave = new SecretKeySpec(bytes, "AES");
    }

    public String cifrar(String texto) {
        try {
            byte[] iv = new byte[BYTES_IV];
            aleatorio.nextBytes(iv);
            Cipher cifra = Cipher.getInstance(ALGORITMO);
            cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(BITS_TAG, iv));
            byte[] cifrado = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + cifrado.length)
                    .put(iv).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar.", e);
        }
    }

    /** The same text always gives the same fingerprint; without the key it cannot be recomputed. */
    public String impressaoDigital(String texto) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(chave.getEncoded(), "HmacSHA256"));
            byte[] resumo = hmac.doFinal(texto.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao calcular a impressão digital.", e);
        }
    }

    public String decifrar(String cifradoBase64) {
        try {
            ByteBuffer dados = ByteBuffer.wrap(Base64.getDecoder().decode(cifradoBase64));
            byte[] iv = new byte[BYTES_IV];
            dados.get(iv);
            byte[] cifrado = new byte[dados.remaining()];
            dados.get(cifrado);
            Cipher cifra = Cipher.getInstance(ALGORITMO);
            cifra.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(BITS_TAG, iv));
            return new String(cifra.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao decifrar.", e);
        }
    }
}
