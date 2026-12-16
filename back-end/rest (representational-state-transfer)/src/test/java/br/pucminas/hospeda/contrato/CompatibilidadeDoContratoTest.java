package br.pucminas.hospeda.contrato;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;
import org.openapitools.openapidiff.core.OpenApiCompare;
import org.openapitools.openapidiff.core.model.ChangedOpenApi;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Section 11.1, step 4, and T21: the new contract is compared with the last published one (openapi-diff, Apache
 * 2.0). Under the same {@code /v1}, only compatible changes are accepted (section 9.6).
 */
class CompatibilidadeDoContratoTest {

    @Test
    void aVersao140ECompativelComA130Publicada() {
        OpenAPI publicada = Contratos.ler(Contratos.ULTIMO_PUBLICADO);
        OpenAPI atual = Contratos.ler(Contratos.ATUAL);

        assertThat(versaoDaApi(atual)).isEqualTo(versaoDaApi(publicada));
        ChangedOpenApi diferencas = OpenApiCompare.fromSpecifications(publicada, atual);

        assertThat(diferencas.isIncompatible())
                .as("mudança incompatível em /v1: %s", diferencas.getChangedOperations())
                .isFalse();
        assertThat(diferencas.getNewEndpoints()).extracting(e -> e.getPathUrl())
                .containsExactly("/publico/hoteis/{hotelId}");
        assertThat(diferencas.getMissingEndpoints()).isEmpty();
    }

    @Test
    void t21RemoverUmCampoSemMudarAVersaoQuebraOBuild() {
        OpenAPI publicada = Contratos.ler(Contratos.ULTIMO_PUBLICADO);
        OpenAPI semTotal = Contratos.ler(Contratos.ATUAL);
        Schema<?> reserva = semTotal.getComponents().getSchemas().get("Reserva");
        reserva.getProperties().remove("total");
        reserva.getRequired().remove("total");

        ChangedOpenApi diferencas = OpenApiCompare.fromSpecifications(publicada, semTotal);

        assertThat(diferencas.isIncompatible()).isTrue();
    }

    @Test
    void tornarUmParametroObrigatorioTambemEIncompativel() {
        OpenAPI publicada = Contratos.ler(Contratos.ULTIMO_PUBLICADO);
        OpenAPI cidadeObrigatoria = Contratos.ler(Contratos.ATUAL);
        cidadeObrigatoria.getPaths().get("/hoteis").getGet().getParameters().getFirst().setRequired(true);

        assertThat(OpenApiCompare.fromSpecifications(publicada, cidadeObrigatoria).isIncompatible())
                .isTrue();
    }

    /** "/v1" in https://api.hospeda.exemplo/v1: only a new major version may break compatibility. */
    private static String versaoDaApi(OpenAPI api) {
        return URI.create(api.getServers().getFirst().getUrl()).getPath();
    }
}
