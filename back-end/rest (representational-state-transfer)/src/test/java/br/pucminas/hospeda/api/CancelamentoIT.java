package br.pucminas.hospeda.api;

import br.pucminas.hospeda.ClienteDaApi.Resposta;
import br.pucminas.hospeda.TesteDeIntegracao;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 17.7: one free cancellation and one with the fee of the first night. */
class CancelamentoIT extends TesteDeIntegracao {

    @Test
    void t13CancelarEm15DeMaioNaoTemMulta() {
        String standard = reservar(viajeMinas, "STD", "2027-05-27", "2027-05-30");

        irPara("2027-05-15T11:00");
        Resposta resposta = viajeMinas.postIdempotente("/v1/reservas/" + standard + "/cancelamento",
                "{\"motivo\": \"Cliente desistiu\"}");

        assertThat(resposta.status()).isEqualTo(201);
        assertThat(resposta.cabecalho("Location")).isEqualTo("/v1/reservas/" + standard + "/cancelamento");
        assertThat(resposta.json().path("multa").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(vendidos("STD", "2027-05-27")).isZero();
    }

    @Test
    void t14CancelarASuiteEm24DeMaioCobra858() {
        String suite = reservar(viajeMinas, "SUI", "2027-05-27", "2027-05-30");

        irPara("2027-05-24T10:00");
        Resposta resposta = viajeMinas.postIdempotente("/v1/reservas/" + suite + "/cancelamento", null);

        assertThat(resposta.status()).isEqualTo(201);
        assertThat(resposta.json().path("multa").decimalValue()).isEqualByComparingTo("858.00");
        assertThat(resposta.corpo()).contains("\"multa\":858.00");
        assertThat(viajeMinas.get("/v1/reservas/" + suite + "/cancelamento").json().path("multa").decimalValue())
                .isEqualByComparingTo("858.00");
        assertThat(vendidos("SUI", "2027-05-28")).isOne();
    }

    @Test
    void t15DepoisDoCancelamentoOLinkSome() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");
        viajeMinas.postIdempotente("/v1/reservas/" + codigo + "/cancelamento", null);

        Resposta reserva = viajeMinas.get("/v1/reservas/" + codigo);

        assertThat(reserva.json().path("status").asText()).isEqualTo("CANCELADA");
        assertThat(reserva.json().path("_links").has("cancelamento")).isFalse();
        assertThat(reserva.json().path("_links").has("self")).isTrue();
        assertThat(reserva.json().has("cancelamentoGratisAte")).isFalse();
        assertThat(reserva.cabecalho("ETag")).isEqualTo("\"v2\"");
    }

    @Test
    void cancelarDeNovoNaoEPermitido() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");
        viajeMinas.postIdempotente("/v1/reservas/" + codigo + "/cancelamento", null);

        Resposta resposta = viajeMinas.postIdempotente("/v1/reservas/" + codigo + "/cancelamento", null);

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.tipoDoProblema()).isEqualTo("transicao-nao-permitida");
        assertThat(vendidos("STD", "2027-06-01")).isZero();
    }

    @Test
    void reservaNaoCanceladaNaoTemCancelamento() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        assertThat(viajeMinas.get("/v1/reservas/" + codigo + "/cancelamento").status()).isEqualTo(404);
    }

    @Test
    void oCancelamentoGravaOWebhookNoOutbox() {
        viajeMinas.post("/v1/webhooks", "{\"url\": \"http://localhost:%d/hooks\", \"eventos\": [\"reserva.cancelada\"]}"
                .formatted(parceiroWebhook.port()));
        String suite = reservar(viajeMinas, "SUI", "2027-05-27", "2027-05-30");

        irPara("2027-05-24T10:00");
        viajeMinas.postIdempotente("/v1/reservas/" + suite + "/cancelamento", null);

        String corpo = jdbc.sql("SELECT corpo FROM entrega_webhook").query(String.class).single();
        assertThat(corpo).isEqualTo("{\"evento\":\"reserva.cancelada\",\"reserva\":\"%s\",\"multa\":858.00,"
                .formatted(suite) + "\"ocorridoEm\":\"2027-05-24T13:00:00Z\"}");
    }

    @Test
    void noShowNoDiaSeguinteSemCheckInCobraOTotal() {
        String suite = reservar(viajeMinas, "SUI", "2027-05-27", "2027-05-30");
        String hospedada = reservar(viajeMinas, "STD", "2027-05-27", "2027-05-30");
        irPara("2027-05-27T15:00");
        assertThat(pousada.post("/v1/gestao/reservas/" + hospedada + "/check-in", null).status()).isEqualTo(200);

        irPara("2027-05-28T00:05");
        Resposta tarefa = operacao.post("/admin/tarefas/no-show", null);

        assertThat(tarefa.json().path("marcadas").get(0).asText()).isEqualTo(suite);
        Resposta reserva = viajeMinas.get("/v1/reservas/" + suite);
        assertThat(reserva.json().path("status").asText()).isEqualTo("NO_SHOW");
        assertThat(reserva.json().path("multaNoShow").decimalValue()).isEqualByComparingTo("2574.00");
        assertThat(viajeMinas.get("/v1/reservas/" + hospedada).json().path("status").asText())
                .isEqualTo("HOSPEDADA");
    }

    @Test
    void checkInAntesDaChegadaNaoEPermitido() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        assertThat(pousada.post("/v1/gestao/reservas/" + codigo + "/check-in", null).status()).isEqualTo(422);
        assertThat(viajeMinas.post("/v1/gestao/reservas/" + codigo + "/check-in", null).status()).isEqualTo(403);
    }
}
