package br.pucminas.aval.testes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The mappings of section 19.5 answer as documented. */
class ExternosSimuladosTest {

    static ExternosSimulados externos;
    static RestClient http;

    @BeforeAll
    static void iniciar() {
        externos = ExternosSimulados.iniciar();
        http = RestClient.create(externos.url());
    }

    @AfterAll
    static void parar() {
        externos.close();
    }

    @Test
    void biroPeloFimDoCpf() {
        assertThat(score(CpfsDeTeste.SCORE_660)).containsEntry("score", 660).containsEntry("restricao", false);
        assertThat(score(CpfsDeTeste.SCORE_450)).containsEntry("score", 450);
        assertThat(score(CpfsDeTeste.SCORE_820)).containsEntry("score", 820);
        assertThat(score(CpfsDeTeste.SCORE_560)).containsEntry("score", 560);
        assertThat(score(CpfsDeTeste.COM_RESTRICAO)).containsEntry("restricao", true);
        assertThat(score(CpfsDeTeste.SCORE_700)).containsEntry("score", 700);
        assertThatThrownBy(() -> score(CpfsDeTeste.BIRO_FORA)).isInstanceOf(HttpServerErrorException.ServiceUnavailable.class);
    }

    @Test
    void envelopeComIdDerivadoDoPedido() {
        String pedido = "6f1c1c1e-0000-4000-8000-000000000001";
        Map<String, Object> envelope = mapa(http.post().uri("/assinatura/v1/envelopes")
                .body(Map.of("pedidoId", pedido, "contratoId", "c")).retrieve().body(Map.class));
        assertThat(envelope).containsEntry("envelopeId", "env-" + pedido);
        Map<String, Object> consulta = mapa(http.get().uri("/assinatura/v1/envelopes/env-" + pedido).retrieve().body(Map.class));
        assertThat(consulta).containsEntry("status", "ASSINADO").containsEntry("envelopeId", "env-" + pedido);
    }

    @Test
    void pixInstavelPagaNaTerceira() {
        externos.limpar();
        var corpo = Map.of("chave", "marta@instavel", "valor", 10);
        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> http.post().uri("/pix/v1/transferencias").body(corpo).retrieve().toBodilessEntity())
                    .isInstanceOf(HttpServerErrorException.ServiceUnavailable.class);
        }
        Map<String, Object> pago = mapa(http.post().uri("/pix/v1/transferencias").body(corpo).retrieve().body(Map.class));
        assertThat(pago).containsEntry("status", "PAGO");
        assertThat((String) pago.get("idFimAFim")).hasSize(32);
    }

    private static Map<String, Object> score(String cpf) {
        return mapa(http.get().uri("/biro/v1/score/" + cpf).retrieve().body(Map.class));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapa(Map<?, ?> corpo) {
        return (Map<String, Object>) corpo;
    }
}
