package br.pucminas.hospeda.api;

import br.pucminas.hospeda.ClienteDaApi;
import br.pucminas.hospeda.ClienteDaApi.Resposta;
import br.pucminas.hospeda.TesteDeIntegracao;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Sections 8.2 and 19: who may call what, the hotel's management routes and the public showcase. */
class EscopoEGestaoIT extends TesteDeIntegracao {

    private static final String GESTAO = "/v1/gestao/hoteis/" + POUSADA;

    @Test
    void semConsumidorIdentificadoPeloGatewayResponde401() {
        Resposta sem = anonimo.get("/v1/hoteis");
        Resposta desconhecido = new ClienteDaApi(porta, "quem-sabe").get("/v1/hoteis");

        assertThat(sem.status()).isEqualTo(401);
        assertThat(sem.tipoDoProblema()).isEqualTo("nao-autenticado");
        assertThat(desconhecido.status()).isEqualTo(401);
    }

    @Test
    void api5ParceiroNaoUsaAsRotasDeGestao() {
        Resposta resposta = viajeMinas.get(GESTAO);

        assertThat(resposta.status()).isEqualTo(403);
        assertThat(resposta.tipoDoProblema()).isEqualTo("fora-do-escopo");
    }

    @Test
    void oHotelSoGereOProprioHotel() {
        assertThat(pousada.get(GESTAO).status()).isEqualTo(200);
        assertThat(pousada.get("/v1/gestao/hoteis/pousada-largo-do-rosario").status()).isEqualTo(404);
        assertThat(pousada.postIdempotente("/v1/reservas", pedidoDeReserva("STD", "2027-06-01", "2027-06-03"))
                .status()).isEqualTo(403);
    }

    @Test
    void rotasAdministrativasSaoDaOperacao() {
        assertThat(viajeMinas.post("/admin/tarefas/no-show", null).status()).isEqualTo(403);
        assertThat(operacao.post("/admin/tarefas/no-show", null).status()).isEqualTo(200);
    }

    @Test
    void vitrinePublicaSemChaveESemPreco() {
        Resposta resposta = anonimo.get("/v1/publico/hoteis/" + POUSADA);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.cabecalho("Cache-Control")).isEqualTo("max-age=600, public");
        assertThat(resposta.json().path("tiposQuarto")).hasSize(3);
        assertThat(resposta.corpo()).doesNotContain("quantidade").doesNotContain("tarifa").doesNotContain("taxa");
    }

    @Test
    void rotaDesconhecidaTambemEProblemDetails() {
        Resposta resposta = viajeMinas.get("/v1/nao-existe");

        assertThat(resposta.status()).isEqualTo(404);
        assertThat(resposta.tipoDoProblema()).as(resposta.corpo()).isEqualTo("recurso-inexistente");
    }

    @Test
    void oHotelMudaTarifaERegraEOParceiroVeNaHora() {
        Resposta tarifa = pousada.enviar("PUT", GESTAO + "/tipos-quarto/STD/tarifas",
                "{\"de\": \"2027-06-11\", \"ate\": \"2027-06-12\", \"valor\": 390.00}");
        Resposta regra = pousada.post(GESTAO + "/regras-minimo-noites",
                "{\"inicio\": \"2027-06-11\", \"fim\": \"2027-06-12\", \"minimo\": 2}");

        assertThat(tarifa.status()).isEqualTo(204);
        assertThat(regra.status()).isEqualTo(201);
        JsonNode opcoes = viajeMinas.get("/v1/hoteis/" + POUSADA
                + "/disponibilidade?chegada=2027-06-11&saida=2027-06-13&adultos=2").json().path("opcoes");
        assertThat(opcoes.get(0).path("tipo").asText()).isEqualTo("STD");
        assertThat(opcoes.get(0).path("total").decimalValue()).isEqualByComparingTo("858.00");
        assertThat(viajeMinas.postIdempotente("/v1/reservas", pedidoDeReserva("STD", "2027-06-12", "2027-06-13"))
                .tipoDoProblema()).isEqualTo("minimo-de-noites");
    }

    @Test
    void novasNoitesComTarifaEntramNoInventario() {
        pousada.enviar("PUT", GESTAO + "/tipos-quarto/SUI/tarifas",
                "{\"de\": \"2027-07-01\", \"ate\": \"2027-07-31\", \"valor\": 650.00}");

        assertThat(viajeMinas.postIdempotente("/v1/reservas", pedidoDeReserva("SUI", "2027-07-10", "2027-07-12"))
                .status()).isEqualTo(201);
    }

    @Test
    void quantidadeAbaixoDoVendidoERecusada() {
        Resposta menos = pousada.enviar("PUT", GESTAO + "/tipos-quarto/SUP",
                "{\"nome\": \"Superior\", \"capacidadeAdultos\": 3, \"quantidade\": 1}");
        Resposta mais = pousada.enviar("PUT", GESTAO + "/tipos-quarto/SUP",
                "{\"nome\": \"Superior\", \"capacidadeAdultos\": 3, \"quantidade\": 5}");

        assertThat(menos.status()).isEqualTo(422);
        assertThat(mais.status()).isEqualTo(200);
        assertThat(jdbc.sql("SELECT total FROM inventario WHERE tipo = 'SUP' AND noite = '2027-05-28'")
                .query(Integer.class).single()).isEqualTo(5);
    }

    @Test
    void lgpdDoisAnosDepoisDoCheckOutOsDadosDoHospedeSaoApagados() {
        String codigo = reservar(viajeMinas, "STD", "2027-05-27", "2027-05-30");
        irPara("2027-05-27T15:00");
        pousada.post("/v1/gestao/reservas/" + codigo + "/check-in", null);
        irPara("2027-05-30T11:00");
        pousada.post("/v1/gestao/reservas/" + codigo + "/check-out", null);

        irPara("2029-05-29T00:05");
        assertThat(operacao.post("/admin/tarefas/lgpd", null).json().path("reservasAnonimizadas").asInt()).isZero();
        irPara("2029-05-31T00:05");
        assertThat(operacao.post("/admin/tarefas/lgpd", null).json().path("reservasAnonimizadas").asInt()).isOne();

        JsonNode reserva = viajeMinas.get("/v1/reservas/" + codigo).json();
        assertThat(reserva.path("status").asText()).isEqualTo("ENCERRADA");
        assertThat(reserva.path("hospede").has("nome")).isFalse();
        assertThat(reserva.path("total").decimalValue()).isEqualByComparingTo("1386.00");
    }
}
