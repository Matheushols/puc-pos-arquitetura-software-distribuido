package br.coop.sol.assistente.indexacao;

import br.coop.sol.assistente.documentos.Documento;

import java.util.ArrayList;
import java.util.List;

/** One passage per section. A long section is divided between lines, and a table repeats its header in each part. */
public final class DivisorDeTrechos {

    static final int TAMANHO_MAXIMO = 1500;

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
        List<String> partes = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        String cabecalhoDaTabela = "";
        for (int i = 0; i < linhas.size(); i++) {
            String linha = linhas.get(i);
            if (i + 1 < linhas.size() && linhas.get(i + 1).matches("\\|[-|: ]+\\|")) {
                cabecalhoDaTabela = linha + "\n" + linhas.get(i + 1) + "\n";
            }
            if (atual.length() + linha.length() > TAMANHO_MAXIMO) {
                partes.add(atual.toString().strip());
                atual.setLength(0);
                atual.append(linha.startsWith("|") ? cabecalhoDaTabela : "");
            }
            atual.append(linha).append('\n');
        }
        partes.add(atual.toString().strip());
        return partes.stream().filter(parte -> !parte.isBlank()).toList();
    }
}
