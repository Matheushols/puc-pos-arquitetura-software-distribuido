package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.app.config.DespachaProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-GCM for the secret fields of plugin configurations (section 17). Each value gets its own random IV,
 * stored with the ciphertext as {@code cifrado:<base64(iv + ciphertext)>}.
 */
@Component
class CifradorDeSegredos {

    static final String PREFIXO = "cifrado:";
    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_TAG_BITS = 128;

    private final SecretKeySpec chave;
    private final SecureRandom aleatorio = new SecureRandom();

    @Autowired
    CifradorDeSegredos(DespachaProperties propriedades) {
        this(propriedades.seguranca() == null ? null : propriedades.seguranca().chaveConfiguracao());
    }

    CifradorDeSegredos(String chaveBase64) {
        this.chave = chaveBase64 == null || chaveBase64.isBlank() ? null : chave(chaveBase64);
    }

    String cifrar(String texto) {
        try {
            byte[] iv = new byte[TAMANHO_IV];
            aleatorio.nextBytes(iv);
            Cipher cifra = Cipher.getInstance(ALGORITMO);
            cifra.init(Cipher.ENCRYPT_MODE, exigirChave(), new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
            byte[] cifrado = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            byte[] tudo = ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
            return PREFIXO + Base64.getEncoder().encodeToString(tudo);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível cifrar um campo secreto", e);
        }
    }

    String decifrar(String valor) {
        if (!cifrado(valor)) {
            return valor;
        }
        try {
            byte[] tudo = Base64.getDecoder().decode(valor.substring(PREFIXO.length()));
            Cipher cifra = Cipher.getInstance(ALGORITMO);
            cifra.init(Cipher.DECRYPT_MODE, exigirChave(), new GCMParameterSpec(TAMANHO_TAG_BITS, tudo, 0, TAMANHO_IV));
            byte[] texto = cifra.doFinal(tudo, TAMANHO_IV, tudo.length - TAMANHO_IV);
            return new String(texto, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Campo secreto ilegível: chave errada ou valor corrompido", e);
        }
    }

    static boolean cifrado(String valor) {
        return valor != null && valor.startsWith(PREFIXO);
    }

    private SecretKeySpec exigirChave() {
        if (chave == null) {
            throw new IllegalStateException(
                    "Defina despacha.seguranca.chave-configuracao para guardar campos secretos de plugins.");
        }
        return chave;
    }

    private static SecretKeySpec chave(String chaveBase64) {
        byte[] bytes = Base64.getDecoder().decode(chaveBase64);
        if (bytes.length != 16 && bytes.length != 24 && bytes.length != 32) {
            throw new IllegalStateException("A chave de configuração precisa ter 16, 24 ou 32 bytes em Base64.");
        }
        return new SecretKeySpec(bytes, "AES");
    }
}
