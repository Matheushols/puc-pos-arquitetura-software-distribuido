package br.pucminas.plantao.modelo.cifra;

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

/**
 * Section 18, data at rest: name and CPF are encrypted with AES-256-GCM, each value with its own random IV.
 * The CPF also gets a keyed hash (HMAC-SHA256), so the reception can find a patient by CPF without decrypting
 * every row, and a leaked table cannot be matched against the 10^11 possible CPFs without the key.
 */
public final class Cifrador {

    private static final String AES = "AES/GCM/NoPadding";
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_TAG_BITS = 128;

    private final SecretKeySpec chaveCifra;
    private final SecretKeySpec chaveHash;
    private final SecureRandom aleatorio = new SecureRandom();

    public Cifrador(String chaveBase64) {
        byte[] chave = decodificar(chaveBase64);
        this.chaveCifra = new SecretKeySpec(chave, "AES");
        this.chaveHash = new SecretKeySpec(derivar(chave, "plantao-hash-de-busca"), "HmacSHA256");
    }

    public String cifrar(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            byte[] iv = new byte[TAMANHO_IV];
            aleatorio.nextBytes(iv);
            Cipher cifra = Cipher.getInstance(AES);
            cifra.init(Cipher.ENCRYPT_MODE, chaveCifra, new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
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
            cifra.init(Cipher.DECRYPT_MODE, chaveCifra, new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
            return new String(cifra.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao decifrar um campo (a chave mudou?)", e);
        }
    }

    /** Deterministic keyed hash, 64 hexadecimal characters. */
    public String hashDeBusca(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chaveHash);
            return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao calcular o hash de busca", e);
        }
    }

    private static byte[] decodificar(String chaveBase64) {
        if (chaveBase64 == null || chaveBase64.isBlank()) {
            throw new IllegalStateException("CHAVE_CIFRA_DADOS não foi informada. Gere uma com: openssl rand -base64 32");
        }
        byte[] chave;
        try {
            chave = Base64.getDecoder().decode(chaveBase64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("CHAVE_CIFRA_DADOS não está em base64. Gere uma com: openssl rand -base64 32");
        }
        if (chave.length != 32) {
            throw new IllegalStateException("CHAVE_CIFRA_DADOS precisa ter 32 bytes (256 bits); tem " + chave.length);
        }
        return chave;
    }

    /** A second key for the hash, so the encryption key is never used for two purposes. */
    private static byte[] derivar(byte[] chave, String finalidade) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(chave, "HmacSHA256"));
            return mac.doFinal(finalidade.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
