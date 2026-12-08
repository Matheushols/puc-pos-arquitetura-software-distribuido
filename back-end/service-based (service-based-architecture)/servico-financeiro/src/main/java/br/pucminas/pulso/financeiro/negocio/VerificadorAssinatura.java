package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.negocio.erros.AssinaturaInvalidaException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Section 17: the gateway signs "timestamp.body" with HMAC-SHA256. Financeiro refuses an invalid signature
 * or a notice older than 5 minutes, so a captured notice cannot be replayed later.
 */
@Component
public class VerificadorAssinatura {

    private static final String ALGORITMO = "HmacSHA256";

    private final byte[] segredo;
    private final Duration validade;
    private final Relogio relogio;

    public VerificadorAssinatura(@Value("${pulso.webhook.segredo-hmac}") String segredo,
                                 @Value("${pulso.webhook.validade-segundos}") long validadeSegundos, Relogio relogio) {
        this.segredo = segredo.getBytes(StandardCharsets.UTF_8);
        this.validade = Duration.ofSeconds(validadeSegundos);
        this.relogio = relogio;
    }

    public void verificar(String timestamp, String assinatura, String corpo) {
        if (timestamp == null || assinatura == null) {
            throw new AssinaturaInvalidaException("Aviso sem assinatura.");
        }
        Instant emitidoEm = instante(timestamp);
        if (Duration.between(emitidoEm, relogio.agora()).abs().compareTo(validade) > 0) {
            throw new AssinaturaInvalidaException("Aviso fora da validade de " + validade.toSeconds() + " segundos.");
        }
        byte[] esperada = assinar(timestamp + "." + corpo);
        if (!MessageDigest.isEqual(esperada, hex(assinatura))) {
            throw new AssinaturaInvalidaException("Assinatura inválida.");
        }
    }

    /** Hex signature of a body, as the gateway computes it. Used by tests and by local tools. */
    public String assinaturaDe(String timestamp, String corpo) {
        return HexFormat.of().formatHex(assinar(timestamp + "." + corpo));
    }

    private byte[] assinar(String conteudo) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO);
            mac.init(new SecretKeySpec(segredo, ALGORITMO));
            return mac.doFinal(conteudo.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 indisponível", e);
        }
    }

    private static Instant instante(String timestamp) {
        try {
            return Instant.ofEpochSecond(Long.parseLong(timestamp));
        } catch (NumberFormatException e) {
            throw new AssinaturaInvalidaException("Timestamp do aviso inválido.");
        }
    }

    private static byte[] hex(String assinatura) {
        try {
            return HexFormat.of().parseHex(assinatura.startsWith("sha256=") ? assinatura.substring(7) : assinatura);
        } catch (IllegalArgumentException e) {
            throw new AssinaturaInvalidaException("Assinatura inválida.");
        }
    }
}
