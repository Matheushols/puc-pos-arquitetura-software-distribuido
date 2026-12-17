package br.pucminas.rotaviva.contratos;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.startupcheck.StartupCheckStrategy;
import org.testcontainers.utility.DockerStatus;
import org.testcontainers.utility.MountableFile;

import com.github.dockerjava.api.DockerClient;

/**
 * Section 9.3: buf lint and buf breaking run in the build, with the real Buf binary in a container,
 * against the published image of the contracts (T19, T20).
 */
class BufIT {

    private static final String IMAGEM_BUF = "bufbuild/buf:1.50.0";
    private static final Path RAIZ = Path.of("..").toAbsolutePath().normalize();
    private static final String TELEMETRIA = "proto/rotaviva/telemetria/v1/telemetria.proto";
    private static final String CONTRA_PUBLICADA = "proto-publicados/rotaviva-1.0.0.binpb";

    @TempDir
    Path copia;

    @Test
    void contratosAtuaisPassamNoLint() {
        ResultadoBuf resultado = buf(copiarContratos(UnaryOperator.identity()), "lint");

        assertThat(resultado.saida()).isEmpty();
        assertThat(resultado.codigo()).isZero();
    }

    @Test
    void versaoAtualECompativelComAPublicada() {
        ResultadoBuf resultado = buf(copiarContratos(UnaryOperator.identity()),
                "breaking", "--against", CONTRA_PUBLICADA);

        assertThat(resultado.codigo()).as(resultado.saida()).isZero();
    }

    @Test
    void campoNovoComNumeroNovoEAprovado() {
        // T19 asks for temperatura_bau = 9, but 9 is reserved (it was bateria_pct): the next free number is 11.
        Path contratos = copiarContratos(proto -> proto.replace(
                "  int64 recebida_ms = 10;\n",
                "  int64 recebida_ms = 10;\n  sint32 temperatura_bau = 11;\n"));

        ResultadoBuf resultado = buf(contratos, "breaking", "--against", CONTRA_PUBLICADA);

        assertThat(resultado.codigo()).as(resultado.saida()).isZero();
    }

    @Test
    void reaproveitarONumeroReservadoNemCompila() {
        Path contratos = copiarContratos(proto -> proto.replace(
                "  int64 recebida_ms = 10;\n",
                "  int64 recebida_ms = 10;\n  sint32 temperatura_bau = 9;\n"));

        ResultadoBuf resultado = buf(contratos, "lint");

        assertThat(resultado.codigo()).isNotZero();
        assertThat(resultado.saida()).contains("reserved");
    }

    @Test
    void mudarONumeroDeUmCampoQuebraOContrato() {
        // T20
        Path contratos = copiarContratos(proto -> proto.replace(
                "uint32 velocidade_kmh = 5;", "uint32 velocidade_kmh = 12;"));

        ResultadoBuf resultado = buf(contratos, "breaking", "--against", CONTRA_PUBLICADA);

        assertThat(resultado.codigo()).isNotZero();
        assertThat(resultado.saida()).contains("velocidade_kmh");
    }

    @Test
    void removerCampoSemReservarQuebraOContrato() {
        Path contratos = copiarContratos(proto -> proto
                .replace("  reserved 9; // was \"bateria_pct\" in version 1.0 (removed)\n", "")
                .replace("  reserved \"bateria_pct\";\n", ""));

        ResultadoBuf resultado = buf(contratos, "breaking", "--against", CONTRA_PUBLICADA);

        assertThat(resultado.codigo()).isNotZero();
        assertThat(resultado.saida()).contains("bateria_pct");
    }

    @Test
    void renomearCampoQuebraOJson() {
        Path contratos = copiarContratos(proto -> proto.replace("uint32 rumo_graus = 6;", "uint32 direcao_graus = 6;"));

        ResultadoBuf resultado = buf(contratos, "breaking", "--against", CONTRA_PUBLICADA);

        assertThat(resultado.codigo()).isNotZero();
        assertThat(resultado.saida()).contains("rumo_graus");
    }

    private Path copiarContratos(UnaryOperator<String> alteracaoNaTelemetria) {
        copiarArvore(RAIZ.resolve("proto"), copia.resolve("proto"));
        copiarArvore(RAIZ.resolve("proto-publicados"), copia.resolve("proto-publicados"));
        copiarArquivo(RAIZ.resolve("buf.yaml"), copia.resolve("buf.yaml"));
        Path telemetria = copia.resolve(TELEMETRIA);
        escrever(telemetria, alteracaoNaTelemetria.apply(ler(telemetria)));
        return copia;
    }

    private static ResultadoBuf buf(Path contratos, String... argumentos) {
        try (GenericContainer<?> buf = new GenericContainer<>(IMAGEM_BUF)
                .withCopyFileToContainer(MountableFile.forHostPath(contratos), "/workspace")
                .withWorkingDirectory("/workspace")
                .withCommand(argumentos)
                .withStartupCheckStrategy(new TerminaComQualquerCodigo().withTimeout(Duration.ofMinutes(2)))) {
            buf.start();
            long codigo = buf.getCurrentContainerInfo().getState().getExitCodeLong();
            return new ResultadoBuf(codigo, buf.getLogs().trim());
        }
    }

    private record ResultadoBuf(long codigo, String saida) {
    }

    /** Buf exits with 100 when it finds problems: the test reads the code instead of failing the start. */
    private static final class TerminaComQualquerCodigo extends StartupCheckStrategy {
        @Override
        public StartupStatus checkStartupState(DockerClient docker, String id) {
            return DockerStatus.isContainerStopped(getCurrentState(docker, id))
                    ? StartupStatus.SUCCESSFUL
                    : StartupStatus.NOT_YET_KNOWN;
        }
    }

    private static void copiarArvore(Path origem, Path destino) {
        try (Stream<Path> arquivos = Files.walk(origem)) {
            arquivos.filter(Files::isRegularFile)
                    .forEach(arquivo -> copiarArquivo(arquivo, destino.resolve(origem.relativize(arquivo).toString())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void copiarArquivo(Path origem, Path destino) {
        try {
            Files.createDirectories(destino.getParent());
            Files.copy(origem, destino);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String ler(Path arquivo) {
        try {
            return Files.readString(arquivo, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void escrever(Path arquivo, String conteudo) {
        try {
            Files.writeString(arquivo, conteudo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
