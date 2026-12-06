package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.FormatoExtrato;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** RN01: the format comes from the content, never from the file extension. */
public final class DetectorFormato {

    private static final int AMOSTRA = 4096;

    private DetectorFormato() {
    }

    public static FormatoExtrato detectar(byte[] conteudo) {
        String inicio = amostra(conteudo);
        if (inicio.startsWith("OFXHEADER:")) {
            return FormatoExtrato.OFX_1;
        }
        String maiusculas = inicio.toUpperCase(Locale.ROOT);
        if (maiusculas.startsWith("<?XML") && (maiusculas.contains("<OFX>") || maiusculas.contains("<?OFX"))) {
            return FormatoExtrato.OFX_2;
        }
        return FormatoExtrato.CSV;
    }

    /** Leading bytes as Latin-1 (any byte decodes), without a UTF-8 BOM and leading blanks. */
    private static String amostra(byte[] conteudo) {
        String texto = new String(conteudo, 0, Math.min(conteudo.length, AMOSTRA), StandardCharsets.ISO_8859_1);
        return texto.replaceFirst("^ï»¿", "").stripLeading();
    }
}
