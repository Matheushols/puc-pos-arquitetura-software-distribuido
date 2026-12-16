package br.pucminas.hospeda.api;

import br.pucminas.hospeda.ClienteDaApi.Resposta;
import br.pucminas.hospeda.TesteDeIntegracao;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Sections 9.5, 9.7 and 17.6: conditional requests with ETag. */
class CondicionaisIT extends TesteDeIntegracao {

    private static final String DISPONIBILIDADE =
            "/v1/hoteis/" + POUSADA + "/disponibilidade?chegada=2027-05-27&saida=2027-05-30&adultos=2";

    @Test
    void t09DisponibilidadeSemMudancaResponde304() {
        Resposta primeira = viajeMinas.get(DISPONIBILIDADE);

        irPara("2027-05-10T14:00:40");
        Resposta segunda = viajeMinas.get(DISPONIBILIDADE, "If-None-Match", primeira.cabecalho("ETag"));

        assertThat(segunda.status()).isEqualTo(304);
        assertThat(segunda.corpo()).isEmpty();
        assertThat(segunda.cabecalho("ETag")).isEqualTo(primeira.cabecalho("ETag"));
    }

    @Test
    void umaReservaMudaOEtagDaDisponibilidade() {
        Resposta antes = viajeMinas.get(DISPONIBILIDADE);
        reservar(reservaJa, "STD", "2027-05-27", "2027-05-30");

        Resposta depois = viajeMinas.get(DISPONIBILIDADE, "If-None-Match", antes.cabecalho("ETag"));

        assertThat(depois.status()).isEqualTo(200);
        assertThat(depois.cabecalho("ETag")).isNotEqualTo(antes.cabecalho("ETag"));
    }

    @Test
    void exemplo176OHotelAlteraEOParceiroRecebe412() {
        String codigo = reservar(viajeMinas, "SUI", "2027-05-27", "2027-05-30");
        String reserva = "/v1/reservas/" + codigo;

        Resposta hotel = pousada.patch(reserva, "{\"hospede\": {\"chegadaPrevista\": \"18:30\"}}",
                "If-Match", "\"v1\"");
        assertThat(hotel.status()).isEqualTo(200);
        assertThat(hotel.cabecalho("ETag")).isEqualTo("\"v2\"");

        Resposta t10 = viajeMinas.patch(reserva, "{\"hospede\": {\"telefone\": \"+55 31 98888-1111\"}}",
                "If-Match", "\"v1\"");
        assertThat(t10.status()).isEqualTo(412);
        assertThat(t10.tipoDoProblema()).isEqualTo("versao-desatualizada");
        assertThat(t10.cabecalho("ETag")).isEqualTo("\"v2\"");

        Resposta relida = viajeMinas.get(reserva);
        assertThat(relida.json().path("hospede").path("chegadaPrevista").asText()).isEqualTo("18:30");
        Resposta segundaTentativa = viajeMinas.patch(reserva,
                "{\"hospede\": {\"telefone\": \"+55 31 98888-1111\"}}", "If-Match", relida.cabecalho("ETag"));
        assertThat(segundaTentativa.status()).isEqualTo(200);
        assertThat(segundaTentativa.json().path("hospede").path("telefone").asText()).isEqualTo("+55 31 98888-1111");
        assertThat(segundaTentativa.json().path("hospede").path("chegadaPrevista").asText()).isEqualTo("18:30");
        assertThat(segundaTentativa.cabecalho("ETag")).isEqualTo("\"v3\"");
    }

    @Test
    void t11PatchSemIfMatch() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        Resposta resposta = viajeMinas.patch("/v1/reservas/" + codigo, "{\"hospede\": {\"telefone\": null}}");

        assertThat(resposta.status()).isEqualTo(428);
        assertThat(resposta.tipoDoProblema()).isEqualTo("precondicao-obrigatoria");
    }

    @Test
    void mergePatchComNullLimpaCampoOpcional() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        Resposta resposta = viajeMinas.patch("/v1/reservas/" + codigo, "{\"hospede\": {\"telefone\": null}}",
                "If-Match", "\"v1\"", "Content-Type", "application/merge-patch+json");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.json().path("hospede").has("telefone")).isFalse();
        assertThat(resposta.json().path("hospede").path("nome").asText()).isEqualTo("Ana Prado");
        assertThat(viajeMinas.patch("/v1/reservas/" + codigo, "{\"hospede\": {\"nome\": null}}",
                "If-Match", "\"v2\"").status()).isEqualTo(400);
    }

    @Test
    void consultaDaReservaTrazEtagDaVersao() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");

        assertThat(viajeMinas.get("/v1/reservas/" + codigo).cabecalho("ETag")).isEqualTo("\"v1\"");
    }
}
