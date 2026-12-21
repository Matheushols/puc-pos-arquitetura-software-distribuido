package br.pucminas.largada.resultados.api;

import br.pucminas.largada.cronometragem.dados.BancoDaCronometragem;
import br.pucminas.largada.cronometragem.dados.BancoDaCronometragem.NovaPassagem;
import br.pucminas.largada.cronometragem.dados.Participante;
import br.pucminas.largada.cronometragem.regras.Ponto;
import br.pucminas.largada.plataforma.dados.ProtecaoDeDados;
import br.pucminas.largada.plataforma.objetos.Armazenamento;
import br.pucminas.largada.plataforma.teste.BrokerSimulado;
import br.pucminas.largada.plataforma.teste.Infraestrutura;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ResultadosIT {

    static final List<Ponto> PONTOS = List.of(new Ponto("LARGADA", 0, 0), new Ponto("KM5", 1, 5000), new Ponto("CHEGADA", 2, 10000));
    static final BrokerSimulado BROKER = new BrokerSimulado();

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrar(registro);
        registro.add("largada.broker-url", BROKER::url);
        registro.add("largada.s3.url", () -> "http://localhost:1");
    }

    @AfterAll
    static void pararBroker() {
        BROKER.close();
    }

    @MockitoBean
    Armazenamento armazenamento;
    @LocalServerPort
    int porta;
    @Autowired
    BancoDaCronometragem banco;
    @Autowired
    ProtecaoDeDados protecao;

    UUID prova = UUID.randomUUID();
    Instant tiro = Instant.now().minusSeconds(7200).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

    @Test
    void classificacao_geral_pelo_bruto_e_por_categoria_pelo_liquido() {
        banco.guardarProva(prova, "Corrida", "BH", tiro, PONTOS);
        corredor(1, "M", "Ana Souza", true, 300, 3300);       // gross 3300, net 3000
        corredor(2, "M", "Bruno Lima", false, 10, 3200);      // gross 3200, net 3190
        corredor(3, "F", "Carla Dias", true, 100, 3250);      // gross 3250, net 3150

        JsonNode geral = api().get().uri("/api/resultados/provas/{id}", prova).retrieve().body(JsonNode.class);
        JsonNode masculino = api().get().uri("/api/resultados/provas/{id}?categoria=M", prova).retrieve().body(JsonNode.class);

        assertThat(geral.path("itens").findValuesAsText("numeroPeito")).containsExactly("2", "3", "1");
        assertThat(geral.path("itens").get(0).path("nome").asText()).isEqualTo("Corredor nº 2");
        assertThat(geral.path("itens").get(1).path("nome").asText()).isEqualTo("Carla Dias");
        assertThat(geral.path("itens").get(2).path("tempoLiquido").asText()).isEqualTo("0:50:00");
        assertThat(masculino.path("itens").findValuesAsText("numeroPeito")).containsExactly("1", "2");
        assertThat(masculino.path("itens").get(0).path("posicaoCategoria").asInt()).isEqualTo(1);
    }

    /** T05 and RN08: out of the ranking until the organizer decides. */
    @Test
    void quem_pulou_um_ponto_fica_em_verificar_ate_o_organizador_aceitar() {
        banco.guardarProva(prova, "Corrida", "BH", tiro, PONTOS);
        corredor(1, "M", "Ana Souza", true, 300, 3300);
        UUID pulou = participante(2, "M", "Diego Alves", true);
        banco.registrarPassagens(List.of(new NovaPassagem(pulou, "LARGADA", tiro.plusSeconds(5), "t"),
                new NovaPassagem(pulou, "CHEGADA", tiro.plusSeconds(2900), "t")));
        banco.recalcular(banco.prova(prova).orElseThrow(), List.of(pulou));

        assertThat(classificados()).containsExactly("1");
        JsonNode aVerificar = api().get().uri("/api/resultados/provas/{id}/verificar", prova).header("X-Chave", "chave-organizador")
                .retrieve().body(JsonNode.class);
        assertThat(aVerificar.findValuesAsText("motivo")).containsExactly("sem passagem em KM5");

        assertThat(revisar(2, "ACEITAR").getStatusCode().value()).isEqualTo(204);
        assertThat(classificados()).containsExactly("2", "1");
        assertThat(revisar(2, "ACEITAR").getStatusCode().value()).isEqualTo(409);
    }

    @Test
    void oficializar_congela_as_posicoes_e_pede_um_certificado_por_corredor() {
        banco.guardarProva(prova, "Corrida", "BH", tiro, PONTOS);
        for (int numero = 1; numero <= 5; numero++) {
            corredor(numero, "M", "Corredor " + numero, true, numero, 3000 + numero);
        }

        JsonNode oficial = api().post().uri("/api/resultados/provas/{id}/oficializacao", prova).header("X-Chave", "chave-organizador")
                .retrieve().body(JsonNode.class);

        assertThat(oficial.path("certificadosPedidos").asInt()).isEqualTo(5);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(BROKER.recebidos("br.largada.resultado.oficializado").stream()
                        .filter(e -> e.corpo().contains(prova.toString()))).hasSize(5));
        JsonNode depois = api().get().uri("/api/resultados/provas/{id}", prova).retrieve().body(JsonNode.class);
        assertThat(depois.path("oficial").asBoolean()).isTrue();
        assertThat(depois.path("itens").get(0).path("status").asText()).isEqualTo("OFICIAL");
        assertThat(depois.path("itens").get(0).path("posicaoGeral").asInt()).isEqualTo(1);
        var deNovo = api().post().uri("/api/resultados/provas/{id}/oficializacao", prova).header("X-Chave", "chave-organizador")
                .retrieve().toEntity(String.class);
        assertThat(deNovo.getStatusCode().value()).isEqualTo(409);
    }

    @Test
    void tiro_dado_depois_da_largada_prevista_recalcula_os_tempos() {
        banco.guardarProva(prova, "Corrida", "BH", tiro, PONTOS);
        corredor(1, "M", "Ana Souza", true, 300, 3300);

        api().post().uri("/api/resultados/provas/{id}/largada", prova).header("X-Chave", "chave-cronometrista")
                .contentType(MediaType.APPLICATION_JSON).body("{\"instante\":\"" + tiro.plusSeconds(60) + "\"}").retrieve().toBodilessEntity();

        JsonNode geral = api().get().uri("/api/resultados/provas/{id}", prova).retrieve().body(JsonNode.class);
        assertThat(geral.path("itens").get(0).path("tempoBruto").asText()).isEqualTo("0:54:00");
    }

    private List<String> classificados() {
        return api().get().uri("/api/resultados/provas/{id}", prova).retrieve().body(JsonNode.class)
                .path("itens").findValuesAsText("numeroPeito");
    }

    private ResponseEntity<String> revisar(int numero, String decisao) {
        return api().post().uri("/api/resultados/provas/{id}/revisoes/{n}", prova, numero).header("X-Chave", "chave-organizador")
                .contentType(MediaType.APPLICATION_JSON).body("{\"decisao\":\"" + decisao + "\"}").retrieve().toEntity(String.class);
    }

    private void corredor(int numero, String categoria, String nome, boolean publico, int largadaS, int chegadaS) {
        UUID id = participante(numero, categoria, nome, publico);
        List<NovaPassagem> passagens = new ArrayList<>();
        passagens.add(new NovaPassagem(id, "LARGADA", tiro.plusSeconds(largadaS), "t"));
        passagens.add(new NovaPassagem(id, "KM5", tiro.plusSeconds(largadaS + chegadaS / 2), "t"));
        passagens.add(new NovaPassagem(id, "CHEGADA", tiro.plusSeconds(chegadaS), "t"));
        banco.registrarPassagens(passagens);
        banco.recalcular(banco.prova(prova).orElseThrow(), List.of(id));
    }

    private UUID participante(int numero, String categoria, String nome, boolean publico) {
        UUID id = UUID.randomUUID();
        banco.guardarParticipante(new Participante(id, prova, numero, "C" + id.toString().substring(0, 12), categoria, protecao.cifrar(nome), publico));
        return id;
    }

    private RestClient api() {
        return RestClient.builder().baseUrl("http://localhost:" + porta)
                .defaultStatusHandler(HttpStatusCode::isError, (pedido, resposta) -> { }).build();
    }
}
