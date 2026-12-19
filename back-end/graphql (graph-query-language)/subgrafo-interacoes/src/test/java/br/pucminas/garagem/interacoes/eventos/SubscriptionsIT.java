package br.pucminas.garagem.interacoes.eventos;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.client.WebSocketGraphQlClient;
import org.springframework.graphql.client.WebSocketGraphQlClientInterceptor;
import org.springframework.web.reactive.socket.client.StandardWebSocketClient;

import br.pucminas.garagem.interacoes.TesteDeInteracoes;
import br.pucminas.garagem.plataforma.identidade.CabecalhosInternos;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;

/** Real WebSocket connections, opened the way the gateway opens them. */
class SubscriptionsIT extends TesteDeInteracoes {

    private static final String PRECO_ALTERADO =
            "subscription { precoAlterado { anuncio { id } precoAnterior precoNovo alteradoEm } }";

    @Autowired
    private ConsumidorPrecos consumidor;
    private final List<Disposable> abertas = new CopyOnWriteArrayList<>();
    private final List<WebSocketGraphQlClient> clientes = new CopyOnWriteArrayList<>();

    @AfterEach
    void fechar() {
        abertas.forEach(Disposable::dispose);
        clientes.forEach(cliente -> cliente.stop().block(Duration.ofSeconds(5)));
    }

    /** T18 and T19. */
    @Test
    void quedaChegaEmAteTresSegundosEAumentoNaoChega() {
        UUID larissa = UUID.randomUUID();
        String anuncio = anunciar("68900.00");
        favoritar(larissa, anuncio);
        List<Map<String, Object>> recebidos = assinar(larissa, null, PRECO_ALTERADO, "precoAlterado");
        List<Map<String, Object>> deOutraPessoa = assinar(UUID.randomUUID(), null, PRECO_ALTERADO, "precoAlterado");
        aguardarAssinaturas();

        mudarPreco(anuncio, "68900.00", "70000.00");
        mudarPreco(anuncio, "70000.00", "66900.00");

        Awaitility.await().atMost(Duration.ofSeconds(3)).until(() -> !recebidos.isEmpty());
        assertThat(recebidos).singleElement().satisfies(evento -> assertThat(evento)
                .containsEntry("precoAnterior", "70000.00").containsEntry("precoNovo", "66900.00")
                .containsEntry("alteradoEm", "2027-03-06T13:15:01Z")
                .containsEntry("anuncio", Map.of("id", anuncio)));
        assertThat(deOutraPessoa).isEmpty();
    }

    /** T20: the drop happens with the consumer stopped and the app disconnected. */
    @Test
    void quedaDuranteAParadaEntregueDepois() {
        UUID larissa = UUID.randomUUID();
        String anuncio = anunciar("68900.00");
        favoritar(larissa, anuncio);

        consumidor.stop();
        mudarPreco(anuncio, "68900.00", "66900.00");
        consumidor.start();
        aguardar(uuid(anuncio), "66900.00", "ATIVO");

        List<Map<String, Object>> recebidos = assinar(larissa, null, PRECO_ALTERADO, "precoAlterado");
        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> recebidos.size() == 1);

        // already delivered: a new connection does not repeat it
        List<Map<String, Object>> denovo = assinar(larissa, null, PRECO_ALTERADO, "precoAlterado");
        Awaitility.await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(3)).until(denovo::isEmpty);
    }

    @Test
    void eventoRepetidoPeloOutboxNaoAvisaDuasVezes() {
        UUID larissa = UUID.randomUUID();
        String anuncio = anunciar("68900.00");
        favoritar(larissa, anuncio);
        long evento = evento(uuid(anuncio), "PRECO_ALTERADO", "66900.00", "68900.00", "ATIVO");
        publicar(evento, uuid(anuncio), "PRECO_ALTERADO", "66900.00", "68900.00", "ATIVO");
        anunciar("10000.00");
        assertThat(jdbc.sql("SELECT count(*) FROM alerta_preco WHERE comprador_id = :c").param("c", larissa)
                .query(Integer.class).single()).isEqualTo(1);
    }

    /** RF11. */
    @Test
    void vendedorRecebeAPropostaNaHora() {
        String anuncio = anunciar("66900.00");
        String assinatura = "subscription { propostaRecebida { valor status anuncio { id } } }";
        List<Map<String, Object>> daLoja = assinar(UUID.randomUUID(), LOJA, assinatura, "propostaRecebida");
        List<Map<String, Object>> deOutra =
                assinar(UUID.randomUUID(), UUID.randomUUID(), assinatura, "propostaRecebida");
        aguardarAssinaturas();

        comprador(UUID.randomUUID()).document("mutation($input: EnviarPropostaInput!) { "
                + "enviarProposta(input: $input) { erros { codigo } } }")
                .variable("input", Map.of("anuncioId", anuncio, "valor", "64000.00")).execute();

        Awaitility.await().atMost(Duration.ofSeconds(3)).until(() -> !daLoja.isEmpty());
        assertThat(daLoja.getFirst()).containsEntry("valor", "64000.00").containsEntry("status", "ABERTA");
        assertThat(deOutra).isEmpty();
    }

    private void favoritar(UUID quem, String anuncio) {
        comprador(quem).document("mutation($id: ID!) { favoritar(anuncioId: $id) { erros { codigo } } }")
                .variable("id", anuncio).execute().path("favoritar.erros").entityList(Object.class).hasSize(0);
    }

    /** The subscription has no acknowledgement in the protocol: give it time to reach the server. */
    private static void aguardarAssinaturas() {
        Awaitility.await().pollDelay(Duration.ofMillis(700)).until(() -> true);
    }

    private List<Map<String, Object>> assinar(UUID usuario, UUID vendedor, String documento, String campo) {
        WebSocketGraphQlClient cliente = WebSocketGraphQlClient
                .builder(URI.create("ws://localhost:" + porta + "/graphql"), new StandardWebSocketClient())
                .interceptor(new WebSocketGraphQlClientInterceptor() {
                    @Override
                    public Mono<Object> connectionInitPayload() {
                        return Mono.just(vendedor == null
                                ? Map.of(CabecalhosInternos.USUARIO, usuario.toString())
                                : Map.of(CabecalhosInternos.USUARIO, usuario.toString(),
                                        CabecalhosInternos.VENDEDOR, vendedor.toString()));
                    }
                }).build();
        clientes.add(cliente);
        List<Map<String, Object>> recebidos = new CopyOnWriteArrayList<>();
        abertas.add(cliente.document(documento).retrieveSubscription(campo)
                .toEntity(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {
                }).subscribe(recebidos::add));
        return recebidos;
    }
}
