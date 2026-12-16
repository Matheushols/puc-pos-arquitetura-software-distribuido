package br.pucminas.hospeda.api;

import br.pucminas.hospeda.ClienteDaApi.Resposta;
import br.pucminas.hospeda.TesteDeIntegracao;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 17 through the API: prices, minimum stay, the last suite and the partner's scope. */
class ReservasIT extends TesteDeIntegracao {

    @Test
    void t01DisponibilidadeDaSuiteNoFeriado() {
        Resposta resposta = viajeMinas.get(
                "/v1/hoteis/" + POUSADA + "/disponibilidade?chegada=2027-05-27&saida=2027-05-30&adultos=2");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.cabecalho("Cache-Control")).isEqualTo("max-age=30, private");
        assertThat(resposta.cabecalho("ETag")).matches("\"d-[0-9a-f]{6}\"");
        JsonNode suite = opcao(resposta.json(), "SUI");
        assertThat(resposta.json().path("noites").asInt()).isEqualTo(3);
        assertThat(suite.path("livres").asInt()).isEqualTo(1);
        assertThat(suite.path("subtotal").decimalValue()).isEqualByComparingTo("2340.00");
        assertThat(suite.path("taxaServico").decimalValue()).isEqualByComparingTo("234.00");
        assertThat(suite.path("total").decimalValue()).isEqualByComparingTo("2574.00");
        assertThat(suite.path("diarias")).hasSize(3);
        assertThat(opcao(resposta.json(), "SUP").path("livres").asInt()).isEqualTo(2);
        assertThat(opcao(resposta.json(), "STD").path("livres").asInt()).isEqualTo(6);
    }

    @Test
    void t01ReservaDaSuiteComPrecoCongeladoELinks() {
        Resposta resposta = viajeMinas.postIdempotente("/v1/reservas",
                pedidoDeReserva("SUI", "2027-05-27", "2027-05-30"));

        assertThat(resposta.status()).isEqualTo(201);
        JsonNode reserva = resposta.json();
        String codigo = reserva.path("codigo").asText();
        assertThat(codigo).matches("HSP-[2-9A-HJ-NP-Z]{6}");
        assertThat(resposta.cabecalho("Location")).isEqualTo("/v1/reservas/" + codigo);
        assertThat(resposta.cabecalho("ETag")).isEqualTo("\"v1\"");
        assertThat(reserva.path("total").decimalValue()).isEqualByComparingTo("2574.00");
        assertThat(reserva.path("cancelamentoGratisAte").asText()).isEqualTo("2027-05-20T23:59:00-03:00");
        assertThat(reserva.path("_links").path("cancelamento").path("method").asText()).isEqualTo("POST");
        assertThat(vendidos("SUI", "2027-05-29")).isEqualTo(2);
        assertThat(vendidos("SUI", "2027-05-30")).isZero();
    }

    @Test
    void t02StandardDe26a30ComTarifasDiferentesPorNoite() {
        Resposta resposta = viajeMinas.postIdempotente("/v1/reservas",
                pedidoDeReserva("STD", "2027-05-26", "2027-05-30"));

        assertThat(resposta.status()).isEqualTo(201);
        assertThat(resposta.json().path("diarias").findValuesAsText("tarifa"))
                .containsExactly("320.0", "420.0", "420.0", "420.0");
        assertThat(resposta.json().path("subtotal").decimalValue()).isEqualByComparingTo("1580.00");
        assertThat(resposta.json().path("total").decimalValue()).isEqualByComparingTo("1738.00");
    }

    @Test
    void t03DuasNoitesNoFeriadoViolamOMinimo() {
        Resposta resposta = reservaJa.postIdempotente("/v1/reservas",
                pedidoDeReserva("STD", "2027-05-28", "2027-05-30"));

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.cabecalho("Content-Type")).startsWith("application/problem+json");
        assertThat(resposta.json().path("type").asText())
                .isEqualTo("https://api.hospeda.exemplo/problemas/minimo-de-noites");
        assertThat(resposta.json().path("detail").asText()).isEqualTo(
                "Estadias que incluem noites entre 27/05 e 29/05 exigem pelo menos 3 noites. A estadia pedida tem 2.");
        assertThat(resposta.json().path("minimoNoites").asInt()).isEqualTo(3);
        assertThat(resposta.json().path("instance").asText()).isEqualTo("/v1/reservas");
        assertThat(vendidos("STD", "2027-05-28")).isZero();
    }

    @Test
    void t04DuasNoitesForaDoFeriado() {
        assertThat(reservaJa.postIdempotente("/v1/reservas", pedidoDeReserva("STD", "2027-06-01", "2027-06-03"))
                .status()).isEqualTo(201);
    }

    @Test
    void ultimaSuiteJaVendidaRespondeConflitoComAlternativas() {
        reservar(viajeMinas, "SUI", "2027-05-27", "2027-05-30");

        Resposta resposta = rotaTurismo.postIdempotente("/v1/reservas",
                pedidoDeReserva("SUI", "2027-05-27", "2027-05-30"));

        assertThat(resposta.status()).isEqualTo(409);
        assertThat(resposta.tipoDoProblema()).isEqualTo("sem-disponibilidade");
        assertThat(resposta.json().path("alternativas").findValuesAsText("tipo")).contains("SUP", "STD");
        assertThat(resposta.json().path("alternativas").get(0).path("livres").asInt()).isPositive();
        assertThat(vendidos("SUI", "2027-05-27")).isEqualTo(2);
    }

    @Test
    void comUmaNoiteCheiaNenhumaNoiteEConsumida() {
        jdbc.sql("UPDATE inventario SET vendidos = total WHERE hotel_id = ? AND tipo = 'STD' AND noite = '2027-06-02'")
                .param(POUSADA).update();

        Resposta resposta = viajeMinas.postIdempotente("/v1/reservas",
                pedidoDeReserva("STD", "2027-06-01", "2027-06-04"));

        assertThat(resposta.status()).isEqualTo(409);
        assertThat(vendidos("STD", "2027-06-01")).isZero();
        assertThat(vendidos("STD", "2027-06-03")).isZero();
    }

    @Test
    void vendasFechadasPeloHotelNaoVendem() {
        Resposta fechar = pousada.enviar("PUT", "/v1/gestao/hoteis/" + POUSADA + "/tipos-quarto/STD/vendas",
                "{\"de\": \"2027-06-10\", \"ate\": \"2027-06-10\", \"fechadas\": true}");
        assertThat(fechar.status()).isEqualTo(204);

        assertThat(viajeMinas.postIdempotente("/v1/reservas", pedidoDeReserva("STD", "2027-06-09", "2027-06-11"))
                .status()).isEqualTo(409);
    }

    @Test
    void capacidadeDoQuartoEDatasPassadas() {
        String tresAdultos = pedidoDeReserva("STD", "2027-06-01", "2027-06-03").replace("\"adultos\": 2",
                "\"adultos\": 3");
        Resposta capacidade = viajeMinas.postIdempotente("/v1/reservas", tresAdultos);
        assertThat(capacidade.status()).isEqualTo(422);
        assertThat(capacidade.tipoDoProblema()).isEqualTo("capacidade-excedida");

        Resposta passado = viajeMinas.postIdempotente("/v1/reservas",
                pedidoDeReserva("STD", "2027-05-05", "2027-05-07"));
        assertThat(passado.status()).isEqualTo(400);

        Resposta longa = viajeMinas.get(
                "/v1/hoteis/" + POUSADA + "/disponibilidade?chegada=2027-05-01&saida=2027-06-15&adultos=2");
        assertThat(longa.status()).isEqualTo(400);
    }

    @Test
    void camposObrigatoriosAusentesListamOsErros() {
        Resposta resposta = viajeMinas.postIdempotente("/v1/reservas",
                "{\"hotelId\": \"" + POUSADA + "\", \"tipo\": \"STD\", \"hospede\": {\"nome\": \"\"}}");

        assertThat(resposta.status()).isEqualTo(400);
        assertThat(resposta.tipoDoProblema()).isEqualTo("requisicao-invalida");
        assertThat(resposta.json().path("erros").findValuesAsText("campo"))
                .contains("chegada", "saida", "adultos", "hospede.nome", "hospede.email");
    }

    @Test
    void t12AlterarADataDeChegadaNaoEPermitido() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        Resposta resposta = viajeMinas.patch("/v1/reservas/" + codigo, "{\"chegada\": \"2027-06-02\"}",
                "If-Match", "\"v1\"");

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.tipoDoProblema()).isEqualTo("alteracao-nao-permitida");
        assertThat(resposta.json().path("campos").get(0).asText()).isEqualTo("chegada");
    }

    @Test
    void api3CamposDePrecoOuStatusNoPatchSaoRecusados() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        Resposta resposta = viajeMinas.patch("/v1/reservas/" + codigo, "{\"total\": 1, \"status\": \"CANCELADA\"}",
                "If-Match", "\"v1\"");

        assertThat(resposta.status()).isEqualTo(400);
        assertThat(viajeMinas.get("/v1/reservas/" + codigo).json().path("total").decimalValue())
                .isEqualByComparingTo("704.00");
    }

    @Test
    void t16ParceiroNaoEnxergaReservaDeOutro() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        Resposta deOutro = reservaJa.get("/v1/reservas/" + codigo);
        Resposta inexistente = reservaJa.get("/v1/reservas/HSP-ZZZZZZ");

        assertThat(deOutro.status()).isEqualTo(404);
        assertThat(deOutro.tipoDoProblema()).isEqualTo("recurso-inexistente");
        assertThat(deOutro.json().path("detail")).isEqualTo(inexistente.json().path("detail"));
        assertThat(reservaJa.patch("/v1/reservas/" + codigo, "{}", "If-Match", "\"v1\"").status()).isEqualTo(404);
        assertThat(reservaJa.postIdempotente("/v1/reservas/" + codigo + "/cancelamento", null).status())
                .isEqualTo(404);
    }

    @Test
    void rn08OHotelVeTodasAsReservasEOParceiroSoAsSuas() {
        reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");
        reservar(reservaJa, "STD", "2027-06-05", "2027-06-07");

        assertThat(pousada.get("/v1/reservas").json().path("itens")).hasSize(2);
        assertThat(viajeMinas.get("/v1/reservas").json().path("itens")).hasSize(1);
    }

    @Test
    void listaDeReservasPaginadaPorCursor() {
        for (int dia = 1; dia <= 5; dia++) {
            reservar(viajeMinas, "STD", "2027-06-%02d".formatted(dia * 2), "2027-06-%02d".formatted(dia * 2 + 1));
        }

        JsonNode primeira = viajeMinas.get("/v1/reservas?limite=2").json();
        String proxima = primeira.path("_links").path("proxima").path("href").asText();
        JsonNode segunda = viajeMinas.get(proxima).json();
        JsonNode terceira = viajeMinas.get(segunda.path("_links").path("proxima").path("href").asText()).json();

        assertThat(primeira.path("itens")).hasSize(2);
        assertThat(segunda.path("itens")).hasSize(2);
        assertThat(terceira.path("itens")).hasSize(1);
        assertThat(terceira.path("_links").has("proxima")).isFalse();
        assertThat(primeira.path("itens").get(1).path("codigo").asText())
                .isLessThan(segunda.path("itens").get(0).path("codigo").asText());
        assertThat(viajeMinas.get("/v1/reservas?limite=101").status()).isEqualTo(400);
    }

    @Test
    void hoteisFiltradosPorCidade() {
        JsonNode todos = viajeMinas.get("/v1/hoteis").json();
        JsonNode tiradentes = viajeMinas.get("/v1/hoteis?cidade=tiradentes").json();

        assertThat(todos.path("itens")).hasSize(2);
        assertThat(tiradentes.path("itens")).hasSize(1);
        assertThat(tiradentes.path("itens").get(0).path("id").asText()).isEqualTo(POUSADA);
        assertThat(tiradentes.path("itens").get(0).path("_links").path("tiposQuarto").path("href").asText())
                .isEqualTo("/v1/hoteis/" + POUSADA + "/tipos-quarto");
    }

    @Test
    void osDadosDoHospedeFicamCifradosNoBanco() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        String nomeNoBanco = jdbc.sql("SELECT hospede_nome_cifrado FROM reserva WHERE codigo = ?").param(codigo)
                .query(String.class).single();

        assertThat(nomeNoBanco).doesNotContain("Ana");
        assertThat(viajeMinas.get("/v1/reservas/" + codigo).json().path("hospede").path("nome").asText())
                .isEqualTo("Ana Prado");
    }

    private static JsonNode opcao(JsonNode disponibilidade, String tipo) {
        for (JsonNode opcao : disponibilidade.path("opcoes")) {
            if (opcao.path("tipo").asText().equals(tipo)) {
                return opcao;
            }
        }
        throw new AssertionError("Sem opção " + tipo + " em " + disponibilidade);
    }
}
