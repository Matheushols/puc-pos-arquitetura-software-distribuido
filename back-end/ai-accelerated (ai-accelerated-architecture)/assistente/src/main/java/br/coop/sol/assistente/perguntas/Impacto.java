package br.coop.sol.assistente.perguntas;

import br.coop.sol.assistente.documentos.Documento;
import br.coop.sol.assistente.documentos.PastaDeDocumentos;
import br.coop.sol.assistente.indexacao.DivisorDeTrechos;
import br.coop.sol.assistente.indexacao.Trecho;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** "What cites RN06?" is a text search. Without AI it is instant and complete (section 13.4). */
@Service
public class Impacto {

    private static final String CODIGO = "(?:RN|RF|UC)\\d{2}|ADR-SOL-\\d{2}";
    private static final Pattern PERGUNTA_DE_IMPACTO = Pattern.compile(
            "(?iu)\\b(cita|citam|citou|afeta|afetad[oa]s?|impact\\w*|mudou|mudar|dependem?)\\b");

    private final PastaDeDocumentos pasta;

    Impacto(PastaDeDocumentos pasta) {
        this.pasta = pasta;
    }

    public record Citante(String arquivo, String titulo, List<String> secoes) {
    }

    public record Resultado(String codigo, List<Citante> citantes) {
    }

    /** The code asked about, when the question is about impact and has exactly one. */
    static Optional<String> codigoDaPergunta(String pergunta) {
        List<String> codigos = Pattern.compile("(?i)\\b(?:" + CODIGO + ")\\b").matcher(pergunta).results()
                .map(MatchResult::group).map(String::toUpperCase).distinct().toList();
        return codigos.size() == 1 && PERGUNTA_DE_IMPACTO.matcher(pergunta).find()
                ? Optional.of(codigos.getFirst()) : Optional.empty();
    }

    /** The document that defines the code does not count as one that cites it. */
    public Resultado de(String codigo) {
        Pattern citacao = Pattern.compile("\\b" + Pattern.quote(codigo.toUpperCase()) + "\\b");
        Pattern definicao = Pattern.compile("(?m)^#{1,4} " + Pattern.quote(codigo.toUpperCase()) + ":");
        return new Resultado(codigo.toUpperCase(), pasta.indexaveis().stream()
                .filter(documento -> citacao.matcher(documento.corpo()).find())
                .filter(documento -> !definicao.matcher(documento.corpo()).find())
                .map(documento -> new Citante(documento.caminho(), documento.titulo(), secoes(documento, citacao)))
                .toList());
    }

    private static List<String> secoes(Documento documento, Pattern citacao) {
        return DivisorDeTrechos.dividir(documento).stream()
                .filter(trecho -> citacao.matcher(trecho.texto()).find())
                .map(Trecho::secao).distinct().toList();
    }
}
