package br.pucminas.lastro.pipeline.filtros;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * OFX 1.x: a plain-text header followed by SGML where leaf tags have no closing tag. The body is
 * decoded with the charset the header declares (RN04), usually CHARSET:1252 in Brazilian banks.
 */
final class ParserOfxSgml {

    private static final Pattern FOLHA = Pattern.compile("<([A-Za-z0-9.]+)>([^<]*)");
    private static final Pattern TRANSACAO = Pattern.compile("<STMTTRN>(.*?)</STMTTRN>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    private ParserOfxSgml() {
    }

    static DocumentoOfx ler(byte[] conteudo) {
        String cabecalho = new String(conteudo, StandardCharsets.ISO_8859_1);
        String texto = new String(conteudo, codificacao(cabecalho));
        int inicioOfx = texto.toUpperCase(Locale.ROOT).indexOf("<OFX>");
        if (inicioOfx < 0) {
            throw new ExtratoInvalidoException("O arquivo OFX não tem o elemento <OFX>.");
        }
        String corpo = texto.substring(inicioOfx);

        Matcher transacoes = TRANSACAO.matcher(corpo);
        List<Map<String, String>> lidas = new ArrayList<>();
        int fimDaConta = corpo.length();
        while (transacoes.find()) {
            fimDaConta = Math.min(fimDaConta, transacoes.start());
            lidas.add(folhas(transacoes.group(1)));
        }
        return new DocumentoOfx(folhas(corpo.substring(0, fimDaConta)), lidas);
    }

    /** CHARSET:1252 means windows-1252; ENCODING:UTF-8 wins over the charset. */
    static Charset codificacao(String cabecalho) {
        String fimDoCabecalho = cabecalho.substring(0, Math.max(0, cabecalho.indexOf('<')));
        Map<String, String> campos = new LinkedHashMap<>();
        for (String linha : fimDoCabecalho.split("\\R")) {
            int separador = linha.indexOf(':');
            if (separador > 0) {
                campos.put(linha.substring(0, separador).strip().toUpperCase(Locale.ROOT), linha.substring(separador + 1).strip());
            }
        }
        if ("UTF-8".equalsIgnoreCase(campos.get("ENCODING"))) {
            return StandardCharsets.UTF_8;
        }
        String charset = campos.getOrDefault("CHARSET", "1252");
        return switch (charset.toUpperCase(Locale.ROOT)) {
            case "1252", "NONE" -> Charset.forName("windows-1252");
            case "ISO-8859-1", "8859-1" -> StandardCharsets.ISO_8859_1;
            default -> Charset.isSupported(charset) ? Charset.forName(charset) : Charset.forName("windows-1252");
        };
    }

    /** The first value of each leaf tag; aggregates (tags with no text) are skipped. */
    private static Map<String, String> folhas(String trecho) {
        Map<String, String> valores = new LinkedHashMap<>();
        Matcher folha = FOLHA.matcher(trecho);
        while (folha.find()) {
            String valor = desescapar(folha.group(2).strip());
            if (!valor.isEmpty()) {
                valores.putIfAbsent(folha.group(1).toUpperCase(Locale.ROOT), valor);
            }
        }
        return valores;
    }

    private static String desescapar(String valor) {
        return valor.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&amp;", "&");
    }
}
