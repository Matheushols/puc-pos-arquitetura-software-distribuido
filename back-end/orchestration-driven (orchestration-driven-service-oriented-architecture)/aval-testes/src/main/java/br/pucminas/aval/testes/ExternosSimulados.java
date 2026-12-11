package br.pucminas.aval.testes;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

/**
 * Bureau, identity, signature and PIX providers in the test process, read from the same docker/wiremock folder the
 * Compose mounts: a test that passes here passes against the containers, and a broken mapping breaks a test.
 */
public final class ExternosSimulados implements AutoCloseable {

    private final WireMockServer servidor;

    private ExternosSimulados(WireMockServer servidor) {
        this.servidor = servidor;
    }

    public static ExternosSimulados iniciar() {
        var servidor = new WireMockServer(options()
                .dynamicPort()
                .usingFilesUnderDirectory(pastaDosMapeamentos().toString())
                .globalTemplating(true));
        servidor.start();
        return new ExternosSimulados(servidor);
    }

    /** Base URL, without a trailing slash; each service appends its own prefix (/biro, /pix, ...). */
    public String url() {
        return "http://localhost:" + servidor.port();
    }

    public WireMockServer servidor() {
        return servidor;
    }

    public List<LoggedRequest> chamadas(String regexDoCaminho) {
        return servidor.findAll(anyRequestedFor(urlPathMatching(regexDoCaminho)));
    }

    /** Clears the request log and the scenario states, keeping the mappings. */
    public void limpar() {
        servidor.resetRequests();
        servidor.resetScenarios();
    }

    @Override
    public void close() {
        servidor.stop();
    }

    private static Path pastaDosMapeamentos() {
        for (Path pasta = Path.of("").toAbsolutePath(); pasta != null; pasta = pasta.getParent()) {
            Path candidata = pasta.resolve("docker").resolve("wiremock");
            if (Files.isDirectory(candidata.resolve("mappings"))) {
                return candidata;
            }
        }
        throw new IllegalStateException("Pasta docker/wiremock não encontrada acima de " + Path.of("").toAbsolutePath());
    }
}
