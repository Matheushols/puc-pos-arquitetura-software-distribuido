package br.pucminas.rotaviva.painel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.protobuf.Any;
import com.google.rpc.BadRequest;
import com.google.rpc.Code;

import br.pucminas.rotaviva.central.v1.CentralGrpc;
import br.pucminas.rotaviva.central.v1.NovaOrdem;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.telemetria.v1.EstadoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.PedidoAcompanhamento;
import br.pucminas.rotaviva.telemetria.v1.PedidoFrota;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerInterceptor;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.StreamObserver;

/** The REST facade against fake gRPC services in process: token, JSON, errors and streams. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "painel.alvo=localhost:1", "painel.certificado=", "management.server.port=0"})
class PainelIT {

    private static final String NOME = "painel-teste";
    private static final Metadata.Key<String> AUTORIZACAO =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final Context.Key<String> TOKEN = Context.key("token");
    private static Server servidor;

    @Autowired
    private TestRestTemplate rest;

    @TestConfiguration
    static class CanalEmProcesso {
        @Bean
        @Primary
        ManagedChannel canalDeTeste() {
            return InProcessChannelBuilder.forName(NOME).directExecutor().build();
        }
    }

    @BeforeAll
    static void subirServicosFalsos() throws Exception {
        ServerInterceptor lerToken = new ServerInterceptor() {
            @Override
            public <Q, R> io.grpc.ServerCall.Listener<Q> interceptCall(io.grpc.ServerCall<Q, R> chamada,
                    Metadata cabecalhos, io.grpc.ServerCallHandler<Q, R> proximo) {
                String valor = cabecalhos.get(AUTORIZACAO);
                return Contexts.interceptCall(Context.current().withValue(TOKEN, valor), chamada, cabecalhos, proximo);
            }
        };
        servidor = InProcessServerBuilder.forName(NOME).directExecutor()
                .addService(ServerInterceptors.intercept(new TelemetriaFalsa(), lerToken))
                .addService(new CentralFalsa())
                .build().start();
    }

    @AfterAll
    static void derrubar() throws InterruptedException {
        servidor.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void consultaRepassaOTokenEDevolveOsNomesDoProto() {
        ResponseEntity<JsonNode> resposta = get("/api/veiculos/1042", "token-paula");

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resposta.getBody().get("placa").asText()).isEqualTo("RVA-1042");
        assertThat(resposta.getBody().get("ultima_posicao").get("latitude_e6").asInt()).isEqualTo(-19_900_000);
    }

    @Test
    void semTokenOStatusUnauthenticatedViraHttp401() {
        ResponseEntity<JsonNode> resposta = get("/api/veiculos/1042", null);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resposta.getBody().get("codigoGrpc").asText()).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    void violacoesDeCampoChegamNoCorpoDoErro() {
        HttpHeaders cabecalhos = cabecalhos("token-paula");
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        var corpo = new HttpEntity<>("{\"motoristaId\": 42, \"tipo\": \"INSTRUCAO_GERAL\", \"instrucao\": \"\"}", cabecalhos);

        ResponseEntity<JsonNode> resposta = rest.exchange("/api/ordens", HttpMethod.POST, corpo, JsonNode.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resposta.getBody().get("violacoes").get(0).get("campo").asText()).isEqualTo("instrucao");
    }

    @Test
    void acompanhamentoDevolveOQueOFluxoEntregouNoTempo() {
        ResponseEntity<JsonNode> resposta = get("/api/veiculos/1042/acompanhamento?segundos=1", "token-paula");

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resposta.getBody().get("eventos")).hasSize(2);
        assertThat(resposta.getBody().get("encerramento").asText()).isEqualTo("tempo de escuta esgotado");
    }

    @Test
    void recusaSemDescricaoExplicaQueFoiABorda() {
        ResponseEntity<JsonNode> resposta = get("/api/frota/acompanhamento?segundos=1", "token-paula");

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(resposta.getBody().get("mensagem").asText()).contains("borda");
    }

    @Test
    void documentacaoTemAsRotasEOEsquemaBearer() {
        ResponseEntity<JsonNode> resposta = rest.getForEntity("/v3/api-docs", JsonNode.class);

        assertThat(resposta.getBody().get("paths").has("/api/veiculos/{veiculoId}")).isTrue();
        assertThat(resposta.getBody().get("components").get("securitySchemes").get("token").get("scheme").asText())
                .isEqualTo("bearer");
    }

    private ResponseEntity<JsonNode> get(String caminho, String token) {
        return rest.exchange(caminho, HttpMethod.GET, new HttpEntity<>(cabecalhos(token)), JsonNode.class);
    }

    private static HttpHeaders cabecalhos(String token) {
        HttpHeaders cabecalhos = new HttpHeaders();
        if (token != null) {
            cabecalhos.setBearerAuth(token);
        }
        return cabecalhos;
    }

    private static final class TelemetriaFalsa extends TelemetriaGrpc.TelemetriaImplBase {

        private static final Posicao POSICAO = Posicao.newBuilder()
                .setVeiculoId(1042).setLatitudeE6(-19_900_000).setLongitudeE6(-43_900_000).build();

        @Override
        public void consultarVeiculo(PedidoVeiculo pedido, StreamObserver<EstadoVeiculo> resposta) {
            if (!"Bearer token-paula".equals(TOKEN.get())) {
                resposta.onError(Status.UNAUTHENTICATED.withDescription("token ausente").asRuntimeException());
                return;
            }
            resposta.onNext(EstadoVeiculo.newBuilder().setVeiculoId(pedido.getVeiculoId()).setPlaca("RVA-1042")
                    .setUltimaPosicao(POSICAO).build());
            resposta.onCompleted();
        }

        @Override
        public void acompanharVeiculo(PedidoAcompanhamento pedido, StreamObserver<Posicao> resposta) {
            resposta.onNext(POSICAO);
            resposta.onNext(POSICAO.toBuilder().setLatitudeE6(-19_899_000).build());
            // stays open, like the real stream, until the panel cancels it
        }

        @Override
        public void acompanharFrota(PedidoFrota pedido, StreamObserver<Posicao> resposta) {
            // what the client sees when Envoy answers 403 itself: a status with no description
            resposta.onError(Status.PERMISSION_DENIED.asRuntimeException());
        }
    }

    private static final class CentralFalsa extends CentralGrpc.CentralImplBase {
        @Override
        public void enviarOrdem(NovaOrdem pedido, StreamObserver<Ordem> resposta) {
            var violacao = BadRequest.FieldViolation.newBuilder().setField("instrucao").setDescription("obrigatoria");
            var status = com.google.rpc.Status.newBuilder()
                    .setCode(Code.INVALID_ARGUMENT_VALUE)
                    .setMessage("instrucao: obrigatoria")
                    .addDetails(Any.pack(BadRequest.newBuilder().addFieldViolations(violacao).build()))
                    .build();
            resposta.onError(StatusProto.toStatusRuntimeException(status));
        }
    }
}
