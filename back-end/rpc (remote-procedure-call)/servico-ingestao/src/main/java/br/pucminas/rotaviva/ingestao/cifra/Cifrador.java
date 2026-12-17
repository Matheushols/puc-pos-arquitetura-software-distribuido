package br.pucminas.rotaviva.ingestao.cifra;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** AES-256-GCM for the drivers' personal data (LGPD, section 18): base64 of nonce followed by ciphertext. */
public final class Cifrador {

    private static final int BYTES_DO_NONCE = 12;
    private static final int BITS_DA_ETIQUETA = 128;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final SecretKeySpec chave;

    public Cifrador(String chaveBase64) {
        byte[] bytes = Base64.getDecoder().decode(chaveBase64);
        if (bytes.length != 32) {
            throw new IllegalArgumentException("a chave de cifra precisa de 32 bytes em base64");
        }
        this.chave = new SecretKeySpec(bytes, "AES");
    }

    public String cifrar(String texto) {
        byte[] nonce = new byte[BYTES_DO_NONCE];
        ALEATORIO.nextBytes(nonce);
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(BITS_DA_ETIQUETA, nonce));
            byte[] cifrado = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(nonce.length + cifrado.length).put(nonce).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("falha ao cifrar", e);
        }
    }

    public String decifrar(String base64) {
        ByteBuffer dados = ByteBuffer.wrap(Base64.getDecoder().decode(base64));
        byte[] nonce = new byte[BYTES_DO_NONCE];
        dados.get(nonce);
        byte[] cifrado = new byte[dados.remaining()];
        dados.get(cifrado);
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(BITS_DA_ETIQUETA, nonce));
            return new String(cifra.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("falha ao decifrar", e);
        }
    }
}
