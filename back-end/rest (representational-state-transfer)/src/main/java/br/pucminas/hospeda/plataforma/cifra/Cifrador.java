package br.pucminas.hospeda.plataforma.cifra;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Section 19, personal data (LGPD): the guest's name, e-mail, phone and notes, and the partners' webhook secrets,
 * are stored with AES-256-GCM, each value with its own random IV.
 */
public final class Cifrador {

    private static final String AES = "AES/GCM/NoPadding";
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_TAG_BITS = 128;

    private final SecretKeySpec chave;
    private final SecureRandom aleatorio = new SecureRandom();

    public Cifrador(String chaveBase64) {
        this.chave = new SecretKeySpec(decodificar(chaveBase64), "AES");
    }

    public String cifrar(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            byte[] iv = new byte[TAMANHO_IV];
            aleatorio.nextBytes(iv);
            Cipher cifra = Cipher.getInstance(AES);
            cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
            byte[] cifrado = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + cifrado.length)
                    .put(iv).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar um campo", e);
        }
    }

    public String decifrar(String cifradoBase64) {
        if (cifradoBase64 == null) {
            return null;
        }
        try {
            ByteBuffer dados = ByteBuffer.wrap(Base64.getDecoder().decode(cifradoBase64));
            byte[] iv = new byte[TAMANHO_IV];
            dados.get(iv);
            byte[] cifrado = new byte[dados.remaining()];
            dados.get(cifrado);
            Cipher cifra = Cipher.getInstance(AES);
            cifra.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
            return new String(cifra.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao decifrar um campo (a chave mudou?)", e);
        }
    }

    private static byte[] decodificar(String chaveBase64) {
        if (chaveBase64 == null || chaveBase64.isBlank()) {
            throw new IllegalStateException(
                    "CHAVE_CIFRA_DADOS não foi informada. Gere uma com: openssl rand -base64 32");
        }
        byte[] chave;
        try {
            chave = Base64.getDecoder().decode(chaveBase64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    "CHAVE_CIFRA_DADOS não está em base64. Gere uma com: openssl rand -base64 32");
        }
        if (chave.length != 32) {
            throw new IllegalStateException("CHAVE_CIFRA_DADOS precisa ter 32 bytes (256 bits); tem " + chave.length);
        }
        return chave;
    }
}
