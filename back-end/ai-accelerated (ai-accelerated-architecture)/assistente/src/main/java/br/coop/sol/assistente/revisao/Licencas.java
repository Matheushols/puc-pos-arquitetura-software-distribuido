package br.coop.sol.assistente.revisao;

import br.coop.sol.assistente.documentos.Documento;
import br.coop.sol.assistente.documentos.PastaDeDocumentos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Second check of section 13.4, without AI. A tool nobody listed has no pattern to look for, so every proper name
 * that the documents of the project never use becomes an alert. A false alarm costs one look; a paid tool, more.
 */
public record Licencas(boolean ok, List<Item> itens) {

    public enum Situacao { PERMITIDA, VEDADA, DESCONHECIDA }

    public record Item(String ferramenta, Situacao situacao, String detalhe) {
    }

    /** A capitalised word in the middle of a sentence, or one with a capital inside, such as "OpenRules". */
    private static final Pattern NOME_PROPRIO = Pattern.compile(
            "(?<=[\\p{L}\\d,;(] |\\*\\*)\\p{Lu}[\\p{L}\\d]+|\\b\\p{L}*\\p{Ll}\\p{Lu}[\\p{L}\\d]*");
    private static final Pattern PALAVRA = Pattern.compile("[\\p{L}\\d]+");

    static Licencas de(Documento adr, PastaDeDocumentos pasta) {
        CatalogoDeLicencas catalogo = CatalogoDeLicencas.ler(pasta);
        List<Item> itens = new ArrayList<>();
        catalogo.permitidasCitadas(adr.corpo())
                .forEach(f -> itens.add(new Item(f.nome(), Situacao.PERMITIDA, f.licenca())));
        catalogo.vedadasCitadas(adr.corpo())
                .forEach(f -> itens.add(new Item(f.nome(), Situacao.VEDADA, f.motivo())));
        Set<String> vocabulario = vocabulario(pasta);
        NOME_PROPRIO.matcher(adr.corpo()).results().map(MatchResult::group).distinct()
                .filter(nome -> !vocabulario.contains(nome.toLowerCase()) && !catalogo.conhece(nome))
                .sorted(Comparator.naturalOrder())
                .forEach(nome -> itens.add(new Item(nome, Situacao.DESCONHECIDA,
                        "Se for uma ferramenta, confira a licença na fonte e inclua em " + CatalogoDeLicencas.CAMINHO)));
        return new Licencas(itens.stream().allMatch(item -> item.situacao() == Situacao.PERMITIDA), itens);
    }

    private static Set<String> vocabulario(PastaDeDocumentos pasta) {
        return pasta.indexaveis().stream()
                .flatMap(documento -> PALAVRA.matcher(documento.corpo()).results())
                .map(palavra -> palavra.group().toLowerCase()).collect(Collectors.toSet());
    }
}
