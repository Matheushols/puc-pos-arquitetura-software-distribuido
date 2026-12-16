package br.pucminas.bloco.adaptadores.saida.boleto;

import br.pucminas.bloco.casosdeuso.portas.BoletoRegistrado;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Cota;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.UnidadeId;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The provider adapter against WireMock with the same mapping the Compose file mounts. */
class GeradorBoletosHttpTest {

    private final WireMockServer provedor = new WireMockServer(options().dynamicPort()
            .usingFilesUnderDirectory("../docker/wiremock").globalTemplating(true));

    @BeforeEach
    void subir() {
        provedor.start();
    }

    @AfterEach
    void parar() {
        provedor.stop();
    }

    @Test
    void registraACobrancaEmCentavosEDevolveNossoNumero() {
        Cobranca cobranca = Cobranca.emitir(CobrancaId.novo(), new Cota(UnidadeId.novo(), Dinheiro.de("730.72")),
                Competencia.de("2026-12"), List.of(), LocalDate.of(2027, 1, 5));

        BoletoRegistrado boleto = new GeradorBoletosHttp(provedor.baseUrl() + "/boletos").registrar(cobranca);

        assertThat(boleto.nossoNumero()).matches("\\d{11}");
        assertThat(boleto.linhaDigitavel()).startsWith("34191.09008").endsWith(" 73072");
        provedor.verify(postRequestedFor(urlEqualTo("/boletos")).withRequestBody(equalToJson("""
                {"seu_numero": "%s", "valor_centavos": 73072, "vencimento": "2027-01-05", "pagador": "%s"}
                """.formatted(cobranca.id(), cobranca.unidade()))));
    }

    @Test
    void provedorForaDoArViraErroDoAdaptador() {
        Cobranca cobranca = Cobranca.emitir(CobrancaId.novo(), new Cota(UnidadeId.novo(), Dinheiro.de("1.00")),
                Competencia.de("2026-12"), List.of(), LocalDate.of(2027, 1, 5));

        assertThatThrownBy(() -> new GeradorBoletosHttp(provedor.baseUrl() + "/inexistente").registrar(cobranca))
                .isInstanceOf(GeradorBoletosHttp.ProvedorDeBoletoIndisponivel.class);
    }
}
