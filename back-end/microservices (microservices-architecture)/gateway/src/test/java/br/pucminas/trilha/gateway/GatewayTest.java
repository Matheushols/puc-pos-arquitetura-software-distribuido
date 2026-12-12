package br.pucminas.trilha.gateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;

/** Routing and profiles of section 9.1, with fake services behind the gateway. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(GatewayTest.ChaveDeTeste.class)
class GatewayTest {

    private static final String EMISSOR = "http://localhost:8180/realms/trilha";
    private static final KeyPair CHAVES = chaves();
    /** Which fake service answered, and the correlation id it received. */
    private static final Map<String, String> RECEBIDOS = new ConcurrentHashMap<>();
    private static final List<String> NOMES = List.of("assinaturas", "aprendizado", "certificados", "avaliacoes",
            "repasses", "busca");
    /** One fake per service: the gateway keeps only host and port of a route's URI. */
    private static final Map<String, HttpServer> SERVICOS = new ConcurrentHashMap<>();

    @Autowired
    WebTestClient http;

    @DynamicPropertySource
    static void rotas(DynamicPropertyRegistry registro) {
        for (String servico : NOMES) {
            HttpServer falso = SERVICOS.computeIfAbsent(servico, GatewayTest::servicoFalso);
            registro.add(servico.toUpperCase() + "_URL", () -> "http://localhost:" + falso.getAddress().getPort());
        }
        registro.add("CATALOGO_URL", () -> "http://localhost:1");
    }

    @AfterAll
    static void parar() {
        SERVICOS.values().forEach(servidor -> servidor.stop(0));
    }

    @Test
    void t20TokenDeAlunoEmRepassesE403NoProprioGateway() {
        http.get().uri("/api/v1/repasses/2026-12").headers(h -> h.setBearerAuth(token("aluno")))
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(RECEBIDOS).doesNotContainKey("/repasses/api/v1/repasses/2026-12");
    }

    @Test
    void instrutorChegaAosRepassesComOIdDeCorrelacao() {
        String correlacao = UUID.randomUUID().toString();
        http.get().uri("/api/v1/repasses/2026-12").headers(h -> {
                    h.setBearerAuth(token("instrutor"));
                    h.set("X-Correlacao-Id", correlacao);
                })
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlacao-Id", correlacao);
        assertThat(RECEBIDOS.get("/repasses/api/v1/repasses/2026-12")).isEqualTo(correlacao);
    }

    @Test
    void semTokenE401ETokenDeOutroEmissorTambem() {
        http.post().uri("/api/v1/compras").exchange().expectStatus().isUnauthorized();
        http.post().uri("/api/v1/compras").headers(h -> h.setBearerAuth(token("aluno", "http://outro/realms/x")))
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void avaliacaoDoCursoVaiParaAvaliacoesENaoParaOCatalogo() {
        http.put().uri("/api/v1/cursos/docker-do-zero/avaliacao").headers(h -> h.setBearerAuth(token("aluno")))
                .exchange().expectStatus().isOk();
        assertThat(RECEBIDOS).containsKey("/avaliacoes/api/v1/cursos/docker-do-zero/avaliacao");
    }

    @Test
    void rotaInternaNaoEExposta() {
        http.get().uri("/api/v1/acessos?alunoId=a&cursoId=b").headers(h -> h.setBearerAuth(token("servico")))
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void servicoForaDoArE503SoNaSuaRota() {
        http.get().uri("/api/v1/cursos/docker-do-zero").exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        http.get().uri("/api/v1/busca?q=docker").exchange().expectStatus().isOk();
    }

    private static String token(String perfil) {
        return token(perfil, EMISSOR);
    }

    private static String token(String perfil, String emissor) {
        try {
            JWTClaimsSet declaracoes = new JWTClaimsSet.Builder()
                    .subject(UUID.randomUUID().toString()).issuer(emissor).audience("trilha-api")
                    .issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(300)))
                    .claim("realm_access", Map.of("roles", List.of(perfil)))
                    .build();
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), declaracoes);
            jwt.sign(new RSASSASigner(CHAVES.getPrivate()));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyPair chaves() {
        try {
            KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
            gerador.initialize(2048);
            return gerador.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer servicoFalso(String nome) {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/", troca -> {
                String correlacao = troca.getRequestHeaders().getFirst("X-Correlacao-Id");
                RECEBIDOS.put("/" + nome + troca.getRequestURI().getPath(), correlacao == null ? "" : correlacao);
                byte[] corpo = "{}".getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().set("Content-Type", "application/json");
                troca.sendResponseHeaders(200, corpo.length);
                try (OutputStream saida = troca.getResponseBody()) {
                    saida.write(corpo);
                }
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @TestConfiguration
    static class ChaveDeTeste {
        @Bean
        @Primary
        ReactiveJwtDecoder decodificadorDeTeste() {
            NimbusReactiveJwtDecoder decodificador = NimbusReactiveJwtDecoder
                    .withPublicKey((RSAPublicKey) CHAVES.getPublic()).build();
            decodificador.setJwtValidator(SegurancaDoGateway.validacao(EMISSOR, "trilha-api"));
            return decodificador;
        }
    }
}
