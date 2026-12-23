package br.coop.sol.assistente.perguntas;

import br.coop.sol.assistente.ModeloDeTexto;
import br.coop.sol.assistente.PropriedadesDoAssistente;
import br.coop.sol.assistente.indexacao.Indice;
import br.coop.sol.assistente.indexacao.Trecho;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Section 13.2: search, answer with the passages found, and check every citation before showing it. */
@Service
public class Perguntas {

    public static final String NAO_ENCONTREI = "não encontrei nos documentos do projeto";

    private static final Logger log = LoggerFactory.getLogger(Perguntas.class);
    private static final String SINAL_DE_NAO_ENCONTRADO = "NAO_ENCONTREI";

    private final Indice indice;
    private final ModeloDeTexto modelo;
    private final Impacto impacto;
    private final int trechosPorPergunta;

    Perguntas(Indice indice, ModeloDeTexto modelo, Impacto impacto, PropriedadesDoAssistente propriedades) {
        this.indice = indice;
        this.modelo = modelo;
        this.impacto = impacto;
        this.trechosPorPergunta = propriedades.trechosPorPergunta();
    }

    public record Resposta(String resposta, boolean encontrada, List<Fonte> fontes) {

        static Resposta naoEncontrada() {
            return new Resposta(NAO_ENCONTREI, false, List.of());
        }
    }

    public Resposta responder(String pergunta) {
        return Impacto.codigoDaPergunta(pergunta).map(this::responderImpacto)
                .orElseGet(() -> responderComModelo(pergunta));
    }

    private Resposta responderComModelo(String pergunta) {
        List<Trecho> trechos = indice.buscar(pergunta, "docs/", trechosPorPergunta);
        if (trechos.isEmpty()) {
            return Resposta.naoEncontrada();
        }
        String resposta = modelo.responder("pergunta",
                "Trechos:\n\n" + Citacoes.numerar(trechos) + "\n\nPergunta: " + pergunta).strip();
        if (resposta.contains(SINAL_DE_NAO_ENCONTRADO)) {
            return Resposta.naoEncontrada();
        }
        if (!Citacoes.validas(resposta, trechos.size())) {
            log.warn("Resposta descartada por citação ausente ou inexistente: {}", resposta);
            return Resposta.naoEncontrada();
        }
        return new Resposta(resposta, true, Citacoes.fontes(resposta, trechos));
    }

    private Resposta responderImpacto(String codigo) {
        List<Impacto.Citante> citantes = impacto.de(codigo).citantes();
        if (citantes.isEmpty()) {
            return Resposta.naoEncontrada();
        }
        List<Fonte> fontes = IntStream.range(0, citantes.size()).mapToObj(i -> new Fonte(i + 1,
                citantes.get(i).arquivo(), String.join("; ", citantes.get(i).secoes()), citantes.get(i).titulo())).toList();
        return new Resposta(codigo + " é citada em " + fontes.stream()
                .map(fonte -> fonte.trecho() + " [" + fonte.numero() + "]").collect(Collectors.joining(", ")) + ".",
                true, fontes);
    }
}
