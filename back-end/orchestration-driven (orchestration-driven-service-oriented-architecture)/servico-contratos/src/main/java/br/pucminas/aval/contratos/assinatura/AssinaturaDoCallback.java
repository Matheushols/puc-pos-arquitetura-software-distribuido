package br.pucminas.aval.contratos.assinatura;

import br.pucminas.aval.contratos.ContratosProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/** The provider signs each callback with HMAC-SHA256 of the exact body: "sha256=<hex>" (section 17). */
@Component
public class AssinaturaDoCallback {

    static final String PREFIXO = "sha256=";

    private final SecretKeySpec chave;

    public AssinaturaDoCallback(ContratosProperties propriedades) {
        this.chave = new SecretKeySpec(propriedades.segredoCallback().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public boolean valida(byte[] corpo, String cabecalho) {
        if (cabecalho == null || !cabecalho.startsWith(PREFIXO)) {
            return false;
        }
        byte[] esperada = calcular(corpo).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(esperada, cabecalho.getBytes(StandardCharsets.UTF_8));
    }

    public String calcular(byte[] corpo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chave);
            return PREFIXO + HexFormat.of().formatHex(mac.doFinal(corpo));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível", e);
        }
    }
}
