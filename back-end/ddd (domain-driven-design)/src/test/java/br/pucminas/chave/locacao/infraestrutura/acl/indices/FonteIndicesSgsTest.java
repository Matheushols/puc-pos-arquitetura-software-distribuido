package br.pucminas.chave.locacao.infraestrutura.acl.indices;

import br.pucminas.chave.locacao.dominio.contrato.IndiceIndisponivel;
import br.pucminas.chave.locacao.dominio.contrato.IndiceReajuste;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T23: the anticorruption layer turns the public series format into the accumulated percentage of the domain. */
class FonteIndicesSgsTest {

    private static final WireMockServer SGS = new WireMockServer(options().dynamicPort()
            .usingFilesUnderDirectory("docker/wiremock"));

    private static FonteIndicesSgs fonte;

    @BeforeAll
    static void subir() {
        SGS.start();
        var series = new SeriesDeIndices(Map.of(
                IndiceReajuste.IPCA, new SeriesDeIndices.Serie(13522, SeriesDeIndices.Tipo.ACUMULADO_12_MESES),
                IndiceReajuste.IGPM, new SeriesDeIndices.Serie(189, SeriesDeIndices.Tipo.MENSAL)),
                new SeriesDeIndices.Integracoes(SGS.baseUrl() + "/indices"));
        fonte = new FonteIndicesSgs(RestClient.builder(), series);
    }

    @AfterAll
    static void descer() {
        SGS.stop();
    }

    @Test
    void t23IpcaAcumuladoComVirgulaDecimal() {
        assertThat(fonte.acumulado12Meses(IndiceReajuste.IPCA, YearMonth.of(2027, 12)).valor())
                .isEqualByComparingTo("4.50");
    }

    /** The 12 monthly values compound to 3,6069%, kept by the domain with two decimals. */
    @Test
    void t23IgpmMensalEhCompostoEmDozeMeses() {
        assertThat(fonte.acumulado12Meses(IndiceReajuste.IGPM, YearMonth.of(2027, 12)).valor())
                .isEqualByComparingTo("3.61");
    }

    @Test
    void mesAindaNaoPublicadoEhIndiceIndisponivel() {
        assertThatThrownBy(() -> TradutorSerieSgs.traduzir(
                List.of(new TradutorSerieSgs.ValorDaSerie("01/11/2027", "4,10")),
                SeriesDeIndices.Tipo.ACUMULADO_12_MESES, YearMonth.of(2027, 12)))
                .isInstanceOf(IndiceIndisponivel.class);
    }

    @Test
    void fonteForaDoArEhIndiceIndisponivel() {
        SGS.stubFor(get(urlPathEqualTo("/indices/dados/serie/bcdata.sgs.13522/dados"))
                .atPriority(1).willReturn(aResponse().withStatus(503)));
        try {
            assertThatThrownBy(() -> fonte.acumulado12Meses(IndiceReajuste.IPCA, YearMonth.of(2027, 12)))
                    .isInstanceOf(IndiceIndisponivel.class);
        } finally {
            SGS.resetToDefaultMappings();
        }
    }
}
