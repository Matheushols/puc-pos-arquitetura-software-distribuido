package br.pucminas.balcao.monolito;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Section 20: the CPF leaves the monolith only as a keyed hash or encrypted with AES-256-GCM for Descontos, which is
 * the single service that has to show it to the PBM.
 */
@Component
class ProtecaoDoCpf {

    private static final int TAMANHO_IV = 12;

    private final byte[] segredoDoHash;
    private final SecretKeySpec chave;
    private final SecureRandom aleatorio = new SecureRandom();

    ProtecaoDoCpf(@Value("${balcao.cpf-hash-segredo}") String hash, @Value("${balcao.cpf-cifra-segredo}") String cifra)
            throws GeneralSecurityException {
        this.segredoDoHash = hash.getBytes(StandardCharsets.UTF_8);
        this.chave = new SecretKeySpec(
                MessageDigest.getInstance("SHA-256").digest(cifra.getBytes(StandardCharsets.UTF_8)), "AES");
    }

    String hash(String cpf) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredoDoHash, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(cpf.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException(erro);
        }
    }

    String cifrar(String cpf) {
        byte[] iv = new byte[TAMANHO_IV];
        aleatorio.nextBytes(iv);
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(128, iv));
            byte[] texto = cifra.doFinal(cpf.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(ByteBuffer.allocate(iv.length + texto.length).put(iv).put(texto).array());
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
