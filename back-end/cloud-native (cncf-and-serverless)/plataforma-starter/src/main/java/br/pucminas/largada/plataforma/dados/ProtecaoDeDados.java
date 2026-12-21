package br.pucminas.largada.plataforma.dados;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;

/** Section 20 (LGPD): the CPF only as a keyed hash, and the name encrypted with AES-256-GCM. */
public class ProtecaoDeDados {

    private static final int TAMANHO_IV = 12;

    private final SecretKeySpec chave;
    private final byte[] segredoDoHash;
    private final SecureRandom aleatorio = new SecureRandom();

    public ProtecaoDeDados(String segredoDaCifra, String segredoDoHash) {
        try {
            this.chave = new SecretKeySpec(MessageDigest.getInstance("SHA-256")
                    .digest(segredoDaCifra.getBytes(StandardCharsets.UTF_8)), "AES");
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException(erro);
        }
        this.segredoDoHash = segredoDoHash == null ? null : segredoDoHash.getBytes(StandardCharsets.UTF_8);
    }

    /** Only the digits count, so "123.456.789-09" and "12345678909" are the same person. */
    public String hashDoCpf(String cpf) {
        if (segredoDoHash == null) {
            throw new IllegalStateException("Este servico nao recebeu o segredo do hash do CPF.");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredoDoHash, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(cpf.replaceAll("\\D", "").getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException(erro);
        }
    }

    public String cifrar(String texto) {
        byte[] iv = new byte[TAMANHO_IV];
        aleatorio.nextBytes(iv);
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(128, iv));
            byte[] cifrado = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException(erro);
        }
    }

    public String decifrar(String cifrado) {
        byte[] bytes = Base64.getDecoder().decode(cifrado);
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(128, bytes, 0, TAMANHO_IV));
            return new String(cifra.doFinal(Arrays.copyOfRange(bytes, TAMANHO_IV, bytes.length)), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException("Nome cifrado com outra chave ou adulterado.", erro);
        }
    }
}
