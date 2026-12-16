package br.pucminas.hospeda.webhooks;

import br.pucminas.hospeda.AvisoFalso;
import br.pucminas.hospeda.ClienteDaApi.Resposta;
import br.pucminas.hospeda.TesteDeIntegracao;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

/** Sections 12, 16.2 and 17.9: signed deliveries, retries with growing waits, circuit breaker and SSRF. */
class WebhooksIT extends TesteDeIntegracao {

    @Autowired
    private DespachanteWebhooks despachante;

    @Test
    void entregaAssinadaQueOParceiroConsegueConferir() {
        parceiroWebhook.stubFor(post(urlEqualTo("/hooks/hospeda")).willReturn(aResponse().withStatus(200)));
        String segredo = cadastrar("/hooks/hospeda", "reserva.criada", "reserva.cancelada")
                .json().path("segredo").asText();
        String codigo = reservar(viajeMinas, "SUI", "2027-05-27", "2027-05-30");

        assertThat(despachante.despacharPendentes()).isOne();

        LoggedRequest recebida = parceiroWebhook.findAll(anyRequestedFor(anyUrl())).getFirst();
        String corpo = recebida.getBodyAsString();
        String assinatura = recebida.getHeader("Hospeda-Assinatura");
        String t = assinatura.substring(2, assinatura.indexOf(','));
        assertThat(recebida.getHeader("Hospeda-Evento")).isEqualTo("reserva.criada");
        assertThat(recebida.getHeader("Hospeda-Entrega")).isNotBlank();
        assertThat(corpo).contains("\"reserva\":\"" + codigo + "\"").contains("\"total\":2574.00");
        assertThat(corpo).doesNotContain("Ana Prado");
        assertThat(Long.parseLong(t)).isEqualTo(em("2027-05-10T14:00").getEpochSecond());
        assertThat(assinatura).endsWith(",v1=" + AssinadorHmac.hmac(segredo, t + "." + corpo));
        assertThat(statusDasEntregas()).containsExactly("ENTREGUE");
    }

    @Test
    void soOsEventosAssinadosEOsDoParceiroDonoDaReserva() {
        parceiroWebhook.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(204)));
        cadastrar("/hooks/viaje-minas", "reserva.cancelada");
        reservaJa.post("/v1/webhooks", corpoDaAssinatura("/hooks/reserva-ja", "reserva.criada"));

        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");
        viajeMinas.postIdempotente("/v1/reservas/" + codigo + "/cancelamento", null);
        despachante.despacharPendentes();

        List<LoggedRequest> recebidas = parceiroWebhook.findAll(anyRequestedFor(anyUrl()));
        assertThat(recebidas).hasSize(1);
        assertThat(recebidas.getFirst().getUrl()).isEqualTo("/hooks/viaje-minas");
        assertThat(recebidas.getFirst().getHeader("Hospeda-Evento")).isEqualTo("reserva.cancelada");
    }

    @Test
    void t19ParceiroForaDoArSeisNovasTentativasDepoisDesiste() {
        parceiroWebhook.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(503)));
        cadastrar("/hooks/fora-do-ar", "reserva.criada");
        reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        despachante.despacharPendentes();
        List<Duration> esperas = List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30),
                Duration.ofHours(2), Duration.ofHours(12), Duration.ofHours(24));
        for (Duration espera : esperas) {
            relogio.avancar(espera.minusSeconds(1));
            assertThat(despachante.despacharPendentes()).as("antes da espera de %s", espera).isZero();
            relogio.avancar(Duration.ofSeconds(1));
            assertThat(despachante.despacharPendentes()).as("depois da espera de %s", espera).isOne();
        }

        assertThat(parceiroWebhook.findAll(anyRequestedFor(anyUrl()))).hasSize(7);
        assertThat(statusDasEntregas()).containsExactly("DESISTIDA");
        assertThat(jdbc.sql("SELECT tentativas FROM entrega_webhook").query(Integer.class).single()).isEqualTo(7);
        assertThat(avisos.enviados()).containsExactly(new AvisoFalso.Aviso("viaje-minas",
                "http://localhost:%d/hooks/fora-do-ar".formatted(parceiroWebhook.port()), "reserva.criada", 7));
        relogio.avancar(Duration.ofDays(3));
        assertThat(despachante.despacharPendentes()).isZero();
    }

    @Test
    void disjuntorSuspendeAUrlDepoisDeDezFalhasSeguidas() {
        parceiroWebhook.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(500)));
        cadastrar("/hooks/instavel", "reserva.criada");
        for (int dia = 1; dia <= 12; dia++) {
            reservar(viajeMinas, "STD", "2027-06-%02d".formatted(dia), "2027-06-%02d".formatted(dia + 1));
        }

        despachante.despacharPendentes();

        assertThat(parceiroWebhook.findAll(anyRequestedFor(anyUrl()))).hasSize(10);
        assertThat(jdbc.sql("SELECT count(*) FROM entrega_webhook WHERE tentativas = 0").query(Integer.class)
                .single()).isEqualTo(2);
        assertThat(jdbc.sql("SELECT suspensa_ate IS NOT NULL FROM assinatura_webhook").query(Boolean.class)
                .single()).isTrue();

        parceiroWebhook.resetAll();
        parceiroWebhook.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200)));
        relogio.avancar(Duration.ofMinutes(9));
        assertThat(despachante.despacharPendentes()).isZero();
        relogio.avancar(Duration.ofMinutes(1));
        assertThat(despachante.despacharPendentes()).isEqualTo(12);
        assertThat(statusDasEntregas()).containsOnly("ENTREGUE");
    }

    @Test
    void t20UrlDaRedeInternaERecusada() {
        Resposta privada = viajeMinas.post("/v1/webhooks",
                "{\"url\": \"https://10.0.0.5/hooks\", \"eventos\": [\"reserva.criada\"]}");
        Resposta loopback = viajeMinas.post("/v1/webhooks",
                "{\"url\": \"https://127.0.0.1/hooks\", \"eventos\": [\"reserva.criada\"]}");
        Resposta semHttps = viajeMinas.post("/v1/webhooks",
                "{\"url\": \"http://viajeminas.exemplo/hooks\", \"eventos\": [\"reserva.criada\"]}");
        Resposta eventoDesconhecido = viajeMinas.post("/v1/webhooks", corpoDaAssinatura("/x", "reserva.paga"));

        assertThat(privada.status()).isEqualTo(422);
        assertThat(privada.tipoDoProblema()).isEqualTo("url-nao-permitida");
        assertThat(loopback.status()).isEqualTo(422);
        assertThat(semHttps.status()).isEqualTo(422);
        assertThat(eventoDesconhecido.status()).isEqualTo(400);
        assertThat(jdbc.sql("SELECT count(*) FROM assinatura_webhook").query(Integer.class).single()).isZero();
    }

    @Test
    void oSegredoSoApareceNaCriacaoEDeleteEIdempotente() {
        Resposta criada = cadastrar("/hooks/hospeda", "reserva.criada");
        String id = criada.json().path("id").asText();

        assertThat(criada.status()).isEqualTo(201);
        assertThat(criada.json().path("segredo").asText()).startsWith("whsec_");
        assertThat(viajeMinas.get("/v1/webhooks/" + id).json().has("segredo")).isFalse();
        assertThat(reservaJa.get("/v1/webhooks/" + id).status()).isEqualTo(404);
        assertThat(viajeMinas.delete("/v1/webhooks/" + id).status()).isEqualTo(204);
        assertThat(viajeMinas.delete("/v1/webhooks/" + id).status()).isEqualTo(204);
        assertThat(viajeMinas.get("/v1/webhooks").json()).isEmpty();
    }

    private Resposta cadastrar(String caminho, String... eventos) {
        return viajeMinas.post("/v1/webhooks", corpoDaAssinatura(caminho, eventos));
    }

    private String corpoDaAssinatura(String caminho, String... eventos) {
        return "{\"url\": \"http://localhost:%d%s\", \"eventos\": [\"%s\"]}"
                .formatted(parceiroWebhook.port(), caminho, String.join("\", \"", eventos));
    }

    private List<String> statusDasEntregas() {
        return jdbc.sql("SELECT status FROM entrega_webhook ORDER BY criada_em").query(String.class).list();
    }
}
