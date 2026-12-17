package br.pucminas.rotaviva.plataforma.rastreamento;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

/** W3C Trace Context header (section 10.4): version-traceid-parentid-flags. */
public record Traceparent(String traceId, String spanId, String flags) {

    private static final Pattern FORMATO = Pattern.compile("00-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})");
    private static final SecureRandom ALEATORIO = new SecureRandom();

    public static Optional<Traceparent> ler(String cabecalho) {
        if (cabecalho == null) {
            return Optional.empty();
        }
        var partes = FORMATO.matcher(cabecalho.trim());
        return partes.matches()
                ? Optional.of(new Traceparent(partes.group(1), partes.group(2), partes.group(3)))
                : Optional.empty();
    }

    public static Traceparent novo() {
        return new Traceparent(hexAleatorio(16), hexAleatorio(8), "01");
    }

    /** The same trace with a new span: what an outgoing call carries. */
    public Traceparent filho() {
        return new Traceparent(traceId, hexAleatorio(8), flags);
    }

    @Override
    public String toString() {
        return "00-" + traceId + "-" + spanId + "-" + flags;
    }

    private static String hexAleatorio(int bytes) {
        byte[] valor = new byte[bytes];
        ALEATORIO.nextBytes(valor);
        return HexFormat.of().formatHex(valor);
    }
}
