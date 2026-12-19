package br.pucminas.garagem.interacoes;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.teste.Pedidos;
import br.pucminas.garagem.plataforma.teste.PostgresDeTeste;
import br.pucminas.garagem.plataforma.teste.RedisDeTeste;

/** The whole subgraph on a real port, with PostgreSQL and Redis. Events arrive through the stream, as in production. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"garagem.contagem-na-resposta=true", "garagem.eventos.espera=200ms"})
@AutoConfigureHttpGraphQlTester
@Import(TesteDeInteracoes.Relogio.class)
public abstract class TesteDeInteracoes {

    protected static final UUID LOJA = UUID.fromString("00000000-0000-4000-8000-000000000101");
    private static final AtomicLong EVENTOS = new AtomicLong(1_000_000);

    @Autowired
    protected StringRedisTemplate redis;
    @Autowired
    protected JdbcClient jdbc;
    @Autowired
    protected RelogioAjustavel relogio;
    @LocalServerPort
    protected int porta;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry propriedades) {
        PostgresDeTeste.registrar(propriedades);
        RedisDeTeste.registrar(propriedades);
    }

    @AfterEach
    void horaCerta() {
        relogio.adiantado = Duration.ZERO;
    }

    protected HttpGraphQlTester visitante() {
        return HttpGraphQlTester.create(WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + porta + "/graphql").build());
    }

    protected HttpGraphQlTester comprador(UUID usuario) {
        return Pedidos.como(visitante(), usuario, "comprador", null);
    }

    protected HttpGraphQlTester dono(UUID vendedor) {
        return Pedidos.como(visitante(), new UUID(5, vendedor.getLeastSignificantBits()), "lojista", vendedor);
    }

    /** A new ad, known to this subgraph through the stream. Returns its public id. */
    protected String anunciar(String preco) {
        UUID id = UUID.randomUUID();
        evento(id, "ANUNCIO_PUBLICADO", preco, null, "ATIVO");
        aguardar(id, preco, "ATIVO");
        return Id.ANUNCIO.publicar(id);
    }

    protected void mudarPreco(String anuncio, String anterior, String novo) {
        evento(uuid(anuncio), "PRECO_ALTERADO", novo, anterior, "ATIVO");
    }

    protected void mudarStatus(String anuncio, String preco, String status) {
        evento(uuid(anuncio), "STATUS_ALTERADO", preco, null, status);
        aguardar(uuid(anuncio), preco, status);
    }

    protected long evento(UUID anuncio, String tipo, String preco, String anterior, String status) {
        long id = EVENTOS.incrementAndGet();
        publicar(id, anuncio, tipo, preco, anterior, status);
        return id;
    }

    protected void publicar(long id, UUID anuncio, String tipo, String preco, String anterior, String status) {
        String dados = "{\"vendedorId\":\"" + LOJA + "\",\"preco\":\"" + preco + "\",\"status\":\"" + status + "\""
                + (anterior == null ? "" : ",\"precoAnterior\":\"" + anterior + "\"") + "}";
        redis.opsForStream().add(StreamRecords.string(Map.of("eventoId", Long.toString(id), "anuncioId",
                anuncio.toString(), "tipo", tipo, "dados", dados, "ocorridoEm", "2027-03-06T13:15:01Z"))
                .withStreamKey("garagem:precos"));
    }

    protected void aguardar(UUID anuncio, String preco, String status) {
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.sql(
                "SELECT count(*) FROM anuncio_ref WHERE id = :id AND preco_atual = :preco AND status = :status")
                .param("id", anuncio).param("preco", new BigDecimal(preco)).param("status", status)
                .query(Integer.class).single() == 1);
    }

    protected static UUID uuid(String anuncio) {
        return Id.ANUNCIO.ler(anuncio).orElseThrow();
    }

    protected static final class RelogioAjustavel extends Clock {

        private volatile Duration adiantado = Duration.ZERO;

        protected void adiantar(Duration quanto) {
            adiantado = quanto;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.now().plus(adiantado);
        }
    }

    @TestConfiguration
    static class Relogio {

        @Bean
        @Primary
        RelogioAjustavel relogioAjustavel() {
            return new RelogioAjustavel();
        }
    }
}
