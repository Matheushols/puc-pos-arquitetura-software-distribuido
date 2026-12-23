package br.coop.sol.assistente.documentos;

import br.coop.sol.assistente.PropriedadesDoAssistente;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** The docs/ folder. Paths are always relative to the repository, as they appear in the citations. */
@Component
public class PastaDeDocumentos {

    /**
     * Not decisions of the project: the prompts have the mistakes of the drafts, the proposals were not accepted and
     * the evaluation has the expected answers.
     */
    private static final List<String> FORA_DO_INDICE = List.of("docs/pedidos/", "docs/adr/propostas/",
            "docs/avaliacao/");

    private final Path raiz;

    public PastaDeDocumentos(PropriedadesDoAssistente propriedades) {
        this.raiz = propriedades.pastaDocumentos();
    }

    /** What the assistant may use as a source: reviewed documents only (section 6.4). */
    public List<Documento> indexaveis() {
        return markdown().stream()
                .filter(documento -> FORA_DO_INDICE.stream().noneMatch(documento.caminho()::startsWith))
                .filter(documento -> documento.rotulo().filter(rotulo -> rotulo != Rotulo.IA_RASCUNHO).isPresent())
                .toList();
    }

    public List<Documento> markdown() {
        return arquivos().stream().filter(arquivo -> arquivo.toString().endsWith(".md"))
                .map(arquivo -> Documento.ler(caminho(arquivo), ler(arquivo))).toList();
    }

    public List<Path> arquivos() {
        try (Stream<Path> arquivos = Files.walk(raiz)) {
            return arquivos.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException erro) {
            throw new UncheckedIOException("Pasta de documentos inacessível: " + raiz, erro);
        }
    }

    public String caminho(Path arquivo) {
        return "docs/" + raiz.relativize(arquivo).toString().replace('\\', '/');
    }

    public String ler(String caminho) {
        return ler(raiz.resolve(caminho.substring("docs/".length())));
    }

    private static String ler(Path arquivo) {
        try {
            return Files.readString(arquivo);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }
}
