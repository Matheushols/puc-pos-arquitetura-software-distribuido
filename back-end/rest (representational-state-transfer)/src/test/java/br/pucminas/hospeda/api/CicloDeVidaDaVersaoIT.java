package br.pucminas.hospeda.api;

import br.pucminas.hospeda.ClienteDaApi.Resposta;
import br.pucminas.hospeda.TesteDeIntegracao;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 9.6: /v1 replaced by a /v2, deprecated in January 2027 and switched off in January 2028. */
@TestPropertySource(properties = {
        "hospeda.api.versoes.v1.deprecacao=2027-01-01T00:00:00-03:00",
        "hospeda.api.versoes.v1.sunset=2028-01-01T00:00:00-03:00",
        "hospeda.api.versoes.v1.sucessora=v2"})
class CicloDeVidaDaVersaoIT extends TesteDeIntegracao {

    @Test
    void duranteOsDozeMesesAVersaoAntigaAvisa() {
        Resposta resposta = viajeMinas.get("/v1/hoteis");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.cabecalho("Deprecation")).isEqualTo("@1798772400");
        assertThat(resposta.cabecalho("Sunset")).isEqualTo("Sat, 1 Jan 2028 03:00:00 GMT");
        assertThat(resposta.cabecalho("Link")).isEqualTo("</v2>; rel=\"successor-version\"");
    }

    @Test
    void t22DepoisDoSunsetResponde410() {
        irPara("2028-01-01T00:00");

        Resposta resposta = viajeMinas.get("/v1/hoteis");

        assertThat(resposta.status()).isEqualTo(410);
        assertThat(resposta.tipoDoProblema()).isEqualTo("versao-desligada");
        assertThat(resposta.cabecalho("Link")).isEqualTo("</v2>; rel=\"successor-version\"");
    }
}
