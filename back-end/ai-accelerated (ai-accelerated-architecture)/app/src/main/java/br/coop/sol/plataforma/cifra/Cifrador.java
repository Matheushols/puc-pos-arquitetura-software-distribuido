package br.coop.sol.plataforma.cifra;

import br.coop.sol.plataforma.PropriedadesDoSol;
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
 * Section 20 (LGPD): names and consumption encrypted with AES-256-GCM, each value with its own IV, and the CPF only
 * as a keyed hash. The keys of the two uses and of the webhook are derived separately from their secrets.
 */
@Component
public class Cifrador {

    private static final String AES = "AES/GCM/NoPadding";
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_TAG_BITS = 128;

    private final SecretKeySpec chaveDaCifra;
    private final byte[] chaveDoHash;
    private final byte[] segredoDosAvisos;
    private final SecureRandom aleatorio = new SecureRandom();

    Cifrador(PropriedadesDoSol propriedades) {
        byte[] segredo = bytes(PropriedadesDoSol.exigir(propriedades.chaveCifra(), "CHAVE_CIFRA"));
        this.chaveDaCifra = new SecretKeySpec(hmac(segredo, bytes("cifra-de-campos")), "AES");
        this.chaveDoHash = hmac(segredo, bytes("hash-de-busca"));
        this.segredoDosAvisos = bytes(PropriedadesDoSol.exigir(propriedades.webhookSecret(), "WEBHOOK_SECRET"));
    }

    public String cifrar(String texto) {
        byte[] iv = new byte[TAMANHO_IV];
        aleatorio.nextBytes(iv);
        byte[] cifrado = aplicar(Cipher.ENCRYPT_MODE, iv, bytes(texto));
        return Base64.getEncoder().encodeToString(
                ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
    }

    public String decifrar(String cifrado) {
        ByteBuffer dados = ByteBuffer.wrap(Base64.getDecoder().decode(cifrado));
        byte[] iv = new byte[TAMANHO_IV];
        dados.get(iv);
        byte[] conteudo = new byte[dados.remaining()];
        dados.get(conteudo);
        return new String(aplicar(Cipher.DECRYPT_MODE, iv, conteudo), StandardCharsets.UTF_8);
    }

    /** The same text always gives the same hash, so a CPF can be found without being stored. */
    public String hashDeBusca(String texto) {
        return HexFormat.of().formatHex(hmac(chaveDoHash, bytes(texto)));
    }

    /** Checks the HMAC-SHA256 of a payment notice, in constant time. */
    public boolean avisoAutentico(String corpo, String assinatura) {
        String esperada = HexFormat.of().formatHex(hmac(segredoDosAvisos, bytes(corpo)));
        return assinatura != null && MessageDigest.isEqual(bytes(esperada), bytes(assinatura));
    }

    private byte[] aplicar(int modo, byte[] iv, byte[] dados) {
        try {
            Cipher cifra = Cipher.getInstance(AES);
            cifra.init(modo, chaveDaCifra, new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
            return cifra.doFinal(dados);
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException("Campo cifrado com outra chave ou adulterado", erro);
        }
    }

    private static byte[] hmac(byte[] chave, byte[] dados) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(chave, "HmacSHA256"));
            return mac.doFinal(dados);
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException(erro);
        }
    }

    private static byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }
}
