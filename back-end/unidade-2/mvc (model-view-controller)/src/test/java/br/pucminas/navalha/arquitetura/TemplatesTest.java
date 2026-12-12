package br.pucminas.navalha.arquitetura;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 13, rule 4, and section 18: templates only show data, always escaped, with no inline code. */
class TemplatesTest {

    private static final Path TEMPLATES = Path.of("src/main/resources/templates");

    // ${@bean...} or *{@bean...}: a template calling a Spring bean.
    private static final Pattern CHAMADA_DE_BEAN = Pattern.compile("[$*]\\{\\s*@");
    private static final Pattern SEM_ESCAPE = Pattern.compile("th:utext|\\[\\(");
    private static final Pattern SCRIPT_INLINE = Pattern.compile("<script(?![^>]*\\bsrc=)[^>]*>|\\son[a-z]+=|\\sstyle=");

    @Test
    @DisplayName("Regra 4: nenhum template chama um bean")
    void semChamadaDeBean() throws IOException {
        assertThat(procurar(CHAMADA_DE_BEAN, true)).isEmpty();
    }

    @Test
    @DisplayName("Nenhum template escreve texto sem escape (th:utext ou [(...)])")
    void semTextoSemEscape() throws IOException {
        assertThat(procurar(SEM_ESCAPE, true)).isEmpty();
    }

    @Test
    @DisplayName("Nenhuma página tem script, evento ou estilo inline (a CSP recusaria)")
    void semCodigoInline() throws IOException {
        // E-mails are left out: mail clients ignore style sheets, and the CSP does not apply to them.
        assertThat(procurar(SCRIPT_INLINE, false)).isEmpty();
    }

    private static List<String> procurar(Pattern padrao, boolean incluirEmails) throws IOException {
        try (Stream<Path> arquivos = Files.walk(TEMPLATES)) {
            return arquivos.filter(a -> a.toString().endsWith(".html"))
                    .filter(a -> incluirEmails || !a.startsWith(TEMPLATES.resolve("email")))
                    .flatMap(a -> linhas(a).stream()
                            .filter(l -> padrao.matcher(l).find())
                            .map(l -> TEMPLATES.relativize(a) + ": " + l.strip()))
                    .toList();
        }
    }

    private static List<String> linhas(Path arquivo) {
        try {
            return Files.readAllLines(arquivo);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
