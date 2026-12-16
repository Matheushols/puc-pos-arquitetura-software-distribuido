package br.pucminas.bloco.arquitetura;

import org.junit.jupiter.api.Test;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * T20: a use case annotated with {@code @Transactional} does not compile, because the casos-de-uso module does not
 * have Spring on its classpath. The source is compiled with exactly the classpath Maven used for that module
 * (written by the dependency plugin to {@code target/classpath-de-compilacao.txt}).
 */
class CompilacaoDosCasosDeUsoTest {

    private static final Path MODULO = Path.of("..", "bloco-casos-de-uso", "target");

    @Test
    void t20CasoDeUsoComTransactionalNaoCompila() throws IOException {
        DiagnosticCollector<JavaFileObject> erros = compilar("FecharMesTransacional");

        assertThat(erros.getDiagnostics()).anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR
                && d.getMessage(null).contains("org.springframework.transaction.annotation"));
    }

    @Test
    void oMesmoCasoDeUsoComAPortaDeTransacaoCompila() throws IOException {
        DiagnosticCollector<JavaFileObject> erros = compilar("FecharMesComPorta");

        assertThat(erros.getDiagnostics()).noneMatch(d -> d.getKind() == Diagnostic.Kind.ERROR);
    }

    private static DiagnosticCollector<JavaFileObject> compilar(String classe) throws IOException {
        String classpath = Files.readString(MODULO.resolve("classpath-de-compilacao.txt")).strip()
                + File.pathSeparator + MODULO.resolve("classes");
        Path saida = Files.createTempDirectory("t20");
        JavaCompiler compilador = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnosticos = new DiagnosticCollector<>();
        compilador.getTask(null, null, diagnosticos,
                List.of("-proc:none", "-classpath", classpath, "-d", saida.toString()), null,
                List.of(fonte(classe))).call();
        return diagnosticos;
    }

    private static JavaFileObject fonte(String classe) throws IOException {
        String codigo;
        try (InputStream arquivo = CompilacaoDosCasosDeUsoTest.class
                .getResourceAsStream("/compilacao/" + classe + ".java.txt")) {
            codigo = new String(arquivo.readAllBytes(), StandardCharsets.UTF_8);
        }
        return new SimpleJavaFileObject(URI.create("string:///br/pucminas/bloco/casosdeuso/fechamento/" + classe
                + ".java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignorarErros) {
                return codigo;
            }
        };
    }
}
