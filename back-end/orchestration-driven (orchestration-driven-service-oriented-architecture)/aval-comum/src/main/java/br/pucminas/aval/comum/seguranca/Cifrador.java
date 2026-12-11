package br.pucminas.aval.comum.seguranca;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** AES-256-GCM with a random nonce in front of the ciphertext. The key is derived from the secret with SHA-256. */
public final class Cifrador {

    private static final int TAMANHO_NONCE = 12;
    private static final int TAMANHO_TAG_BITS = 128;

    private final SecretKeySpec chave;
    private final SecureRandom aleatorio = new SecureRandom();

    public Cifrador(String segredo) {
        if (segredo == null || segredo.length() < 16) {
            throw new IllegalArgumentException("O segredo da cifra precisa ter pelo menos 16 caracteres.");
        }
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(segredo.getBytes(StandardCharsets.UTF_8));
            this.chave = new SecretKeySpec(bytes, "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    public byte[] cifrar(byte[] claro) {
        try {
            byte[] nonce = new byte[TAMANHO_NONCE];
            aleatorio.nextBytes(nonce);
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, nonce));
            byte[] cifrado = cifra.doFinal(claro);
            return ByteBuffer.allocate(nonce.length + cifrado.length).put(nonce).put(cifrado).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar", e);
        }
    }

    public byte[] decifrar(byte[] dados) {
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, dados, 0, TAMANHO_NONCE));
            return cifra.doFinal(dados, TAMANHO_NONCE, dados.length - TAMANHO_NONCE);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Dado cifrado inválido ou chave errada", e);
        }
    }

    public String cifrarTexto(String texto) {
        return Base64.getEncoder().encodeToString(cifrar(texto.getBytes(StandardCharsets.UTF_8)));
    }

    public String decifrarTexto(String base64) {
        return new String(decifrar(Base64.getDecoder().decode(base64)), StandardCharsets.UTF_8);
    }
}
