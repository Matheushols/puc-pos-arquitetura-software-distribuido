package br.pucminas.bloco.aplicacao;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 17: who may do what, checked from the token to the use case. */
class SegurancaIT extends TesteDeIntegracao {

    @Test
    void semTokenEh401() throws Exception {
        Resposta resposta = api(GET, "/api/v1/condominios/ipe/inadimplentes", null);

        assertThat(resposta.status()).isEqualTo(401);
        assertThat(resposta.corpo().get("title").asText()).isEqualTo("nao-autenticado");
        assertThat(api(GET, "/api/v1/condominios/ipe/inadimplentes", "token-inventado-qualquer").status())
                .isEqualTo(401);
    }

    @Test
    void healthEhPublico() throws Exception {
        assertThat(api(GET, "/actuator/health", null).status()).isEqualTo(200);
    }

    @Test
    void condominoNaoFechaMesNemVeInadimplentes() throws Exception {
        assertThat(api(POST, "/api/v1/condominios/ipe/competencias/2026-12/fechamento", morador("302")).status())
                .isEqualTo(403);
        assertThat(api(GET, "/api/v1/condominios/ipe/inadimplentes", morador("302")).status()).isEqualTo(403);
    }

    @Test
    void condominoSoVeEReservaPelaPropriaUnidade() throws Exception {
        relogio.irPara("2027-01-05T10:00");

        assertThat(api(GET, "/api/v1/unidades/" + unidade("504") + "/cobrancas", morador("302")).status())
                .isEqualTo(403);
        assertThat(api(POST, "/api/v1/unidades/" + unidade("504") + "/reservas", morador("302"),
                Map.of("area", "SALAO_FESTAS", "dia", "2027-01-16")).status()).isEqualTo(403);
        assertThat(api(GET, "/api/v1/unidades/" + unidade("302") + "/cobrancas", morador("302")).status())
                .isEqualTo(200);
    }

    @Test
    void condominoNaoCancelaReservaDeOutro() throws Exception {
        relogio.irPara("2027-01-05T10:00");
        Resposta reserva = api(POST, "/api/v1/unidades/" + unidade("302") + "/reservas", morador("302"),
                Map.of("area", "CHURRASQUEIRA", "dia", "2027-01-16"));

        assertThat(api(DELETE, "/api/v1/reservas/" + reserva.corpo().get("id").asText(), morador("1101")).status())
                .isEqualTo(403);
        assertThat(api(DELETE, "/api/v1/reservas/" + reserva.corpo().get("id").asText(), morador("302")).status())
                .isEqualTo(200);
    }

    @Test
    void administradoraNaoMexeEmUnidadeDeCondominioQueNaoExiste() throws Exception {
        assertThat(api(GET, "/api/v1/condominios/inexistente/unidades", ADMINISTRADORA).status()).isEqualTo(404);
        // The síndico of the Ipê does not manage other buildings.
        assertThat(api(GET, "/api/v1/condominios/jatoba/unidades", SINDICO).status()).isIn(403, 404);
    }

    @Test
    void webhookSemAssinaturaValidaEh401EnaoPagaNada() throws Exception {
        String corpo = json.writeValueAsString(Map.of("evento", "boleto.pago", "nosso_numero", "00000000001",
                "pago_em", "2027-01-05", "valor_centavos", 73072));

        mvc.perform(post("/webhooks/boletos").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Assinatura", "0".repeat(64)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/webhooks/boletos").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void comandoSemTokenNaoRoda() throws Exception {
        Execucao execucao = cli("fechar-mes", "--condominio", "ipe", "--competencia", "2026-12", "--token",
                "token-que-nao-existe");

        assertThat(execucao.codigo()).isEqualTo(1);
        assertThat(execucao.erros()).contains("BLOCO_TOKEN_SINDICO");
        // Nothing ran: December is still open.
        assertThat(api(GET, "/api/v1/condominios/ipe/competencias/2026-12/prestacao-de-contas", SINDICO).status())
                .isEqualTo(409);
    }
}
