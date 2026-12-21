package br.pucminas.largada.receptor;

import br.pucminas.largada.plataforma.teste.Infraestrutura;
import io.nats.client.Connection;
import io.nats.client.JetStreamManagement;
import io.nats.client.Nats;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LeiturasIT {

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrarSemBanco(registro);
    }

    @LocalServerPort
    int porta;

    @Test
    void guarda_o_lote_no_jetstream_antes_de_responder_e_descarta_o_lote_repetido() throws Exception {
        UUID prova = UUID.randomUUID();
        String lote = """
                {"provaId":"%s","ponto":"KM5","tapeteId":"tapete-km5","leituras":[
                  {"chip":"A-00001","instante":"2027-04-25T09:25:00.120Z"},
                  {"chip":"A-00001","instante":"2027-04-25T09:25:02.500Z"},
                  {"chip":"A-00002","instante":"2027-04-25T09:25:03Z"}]}""".formatted(prova);

        for (int vez = 0; vez < 2; vez++) {
            var resposta = enviar(lote, "chave-cronometrista");
            assertThat(resposta.getStatusCode().value()).isEqualTo(202);
        }

        try (Connection conexao = Nats.connect(Infraestrutura.natsUrl())) {
            JetStreamManagement gestao = conexao.jetStreamManagement();
            long guardadas = gestao.getStreamInfo("LEITURAS",
                    io.nats.client.api.StreamInfoOptions.filterSubjects("leituras." + prova + ".>")).getStreamState().getSubjectCount();
            assertThat(gestao.getStreamInfo("LEITURAS", io.nats.client.api.StreamInfoOptions.filterSubjects("leituras." + prova + ".>"))
                    .getStreamState().getSubjects().getFirst().getCount()).isEqualTo(3);
            assertThat(guardadas).isEqualTo(1);
            assertThat(gestao.getConsumerInfo("LEITURAS", "processador").getConsumerConfiguration().getMaxAckPending()).isEqualTo(800);
        }
    }

    @Test
    void so_o_cronometrista_envia_leituras() {
        var resposta = enviar("""
                {"provaId":"%s","ponto":"KM5","tapeteId":"t","leituras":[{"chip":"A","instante":"2027-04-25T09:25:00Z"}]}"""
                .formatted(UUID.randomUUID()), "chave-fotografo");

        assertThat(resposta.getStatusCode().value()).isEqualTo(401);
    }

    private org.springframework.http.ResponseEntity<String> enviar(String corpo, String chave) {
        return RestClient.builder().baseUrl("http://localhost:" + porta)
                .defaultStatusHandler(HttpStatusCode::isError, (pedido, resposta) -> { }).build()
                .post().uri("/api/cronometragem/leituras").header("X-Chave", chave)
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().toEntity(String.class);
    }
}
