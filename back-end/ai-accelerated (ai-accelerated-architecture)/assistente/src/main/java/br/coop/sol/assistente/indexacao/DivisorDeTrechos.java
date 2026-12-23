package br.coop.sol.assistente.indexacao;

import br.coop.sol.assistente.documentos.Documento;

import java.util.ArrayList;
import java.util.List;

/** One passage per section. A long text is divided between lines, and a long table has one passage for each row. */
public final class DivisorDeTrechos {

    static final int TAMANHO_MAXIMO = 800;

    private static final String SEPARADOR_DE_TABELA = "\\|[-|: ]+\\|";
    private static final String ALTERNATIVAS = "Alternativas";
    private static final String DECISAO = "Decisão";

    private DivisorDeTrechos() {
    }

    public static List<Trecho> dividir(Documento documento) {
        List<Trecho> trechos = new ArrayList<>();
        String secao = "Introdução";
        List<String> linhas = new ArrayList<>();
        for (String linha : documento.corpo().lines().toList()) {
            if (linha.matches("#{2,4} .+")) {
                adicionar(trechos, documento, secao, linhas);
                secao = linha.replaceFirst("^#+ ", "").strip();
                linhas.clear();
            } else if (!linha.startsWith("# ")) {
                linhas.add(linha);
            }
        }
        adicionar(trechos, documento, secao, linhas);
        return trechos.stream().map(trecho -> comDecisao(trecho, trechos)).toList();
    }

    /** The refused options of an ADR, read without the decision, look like options that are open. */
    private static Trecho comDecisao(Trecho trecho, List<Trecho> doMesmoDocumento) {
        if (!trecho.secao().equals(ALTERNATIVAS)) {
            return trecho;
        }
        return doMesmoDocumento.stream().filter(outro -> outro.secao().equals(DECISAO)).findFirst()
                .map(decisao -> new Trecho(trecho.caminho(), trecho.documento(), trecho.secao(),
                        "Alternativas avaliadas:\n" + trecho.texto() + "\n\nDecisão tomada: " + decisao.texto()))
                .orElse(trecho);
    }

    private static void adicionar(List<Trecho> trechos, Documento documento, String secao, List<String> linhas) {
        for (String parte : partes(linhas)) {
            trechos.add(new Trecho(documento.caminho(), documento.titulo(), secao, parte));
        }
    }

    private static List<String> partes(List<String> linhas) {
        String inteiro = String.join("\n", linhas).strip();
        if (inteiro.isEmpty()) {
            return List.of();
        }
        return inteiro.length() <= TAMANHO_MAXIMO ? List.of(inteiro) : dividirLongo(inteiro.lines().toList());
    }

    /** Rows of a glossary or of questions and answers are separate facts: together, the model reads the wrong one. */
    private static List<String> dividirLongo(List<String> linhas) {
        List<String> partes = new ArrayList<>();
        StringBuilder texto = new StringBuilder();
        String cabecalho = "";
        for (int i = 0; i < linhas.size(); i++) {
            String linha = linhas.get(i);
            if (i + 1 < linhas.size() && linhas.get(i + 1).matches(SEPARADOR_DE_TABELA)) {
                cabecalho = linha + "\n" + linhas.get(++i) + "\n";
            } else if (linha.startsWith("|")) {
                partes.add(cabecalho + linha);
            } else {
                if (texto.length() + linha.length() > TAMANHO_MAXIMO) {
                    partes.add(texto.toString().strip());
                    texto.setLength(0);
                }
                texto.append(linha).append('\n');
            }
        }
        partes.add(texto.toString().strip());
        return partes.stream().filter(parte -> !parte.isBlank()).toList();
    }
}
