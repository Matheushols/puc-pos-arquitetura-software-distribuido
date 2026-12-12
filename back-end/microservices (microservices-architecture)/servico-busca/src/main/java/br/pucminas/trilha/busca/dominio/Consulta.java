package br.pucminas.trilha.busca.dominio;

import java.util.Locale;
import java.util.Set;

/** A search of section 16.1: text, filters and order, already validated. */
public record Consulta(String texto, String categoria, String nivel, Ordem ordem, int tamanho) {

    public static final int TAMANHO_MAXIMO = 50;
    private static final Set<String> NIVEIS = Set.of("INICIANTE", "INTERMEDIARIO", "AVANCADO");

    public enum Ordem { RELEVANCIA, NOTA, PRECO, RECENTES }

    public static Consulta de(String texto, String categoria, String nivel, String ordem, Integer tamanho) {
        String nivelNormalizado = vazioParaNulo(nivel) == null ? null : nivel.toUpperCase(Locale.ROOT);
        if (nivelNormalizado != null && !NIVEIS.contains(nivelNormalizado)) {
            throw new IllegalArgumentException("Nível desconhecido: " + nivel);
        }
        Ordem ordemEscolhida = vazioParaNulo(ordem) == null ? Ordem.RELEVANCIA
                : Ordem.valueOf(ordem.toUpperCase(Locale.ROOT));
        int quantos = tamanho == null ? 20 : Math.max(1, Math.min(TAMANHO_MAXIMO, tamanho));
        return new Consulta(vazioParaNulo(texto), vazioParaNulo(categoria), nivelNormalizado, ordemEscolhida, quantos);
    }

    private static String vazioParaNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
