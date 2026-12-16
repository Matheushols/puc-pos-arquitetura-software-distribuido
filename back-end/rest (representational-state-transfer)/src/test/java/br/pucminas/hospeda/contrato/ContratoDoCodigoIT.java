package br.pucminas.hospeda.contrato;

import br.pucminas.hospeda.ClienteDaApi;
import br.pucminas.hospeda.TesteDeIntegracao;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.parser.OpenAPIV3Parser;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Section 11.1, step 3: the OpenAPI generated from the code (springdoc) must offer the same operations, with the
 * same parameters, as the contract reviewed with the partners. A difference without a new review breaks the build.
 */
class ContratoDoCodigoIT extends TesteDeIntegracao {

    @Test
    void oCodigoCumpreOContratoRevisado() {
        OpenAPI revisado = Contratos.ler(Contratos.ATUAL);
        String gerado = new ClienteDaApi(porta, null).get("/v3/api-docs").corpo();
        OpenAPI doCodigo = new OpenAPIV3Parser().readContents(gerado).getOpenAPI();

        Map<String, Set<String>> esperado = operacoes(revisado, basePath(revisado));
        Map<String, Set<String>> obtido = operacoes(doCodigo, "");

        assertThat(obtido.keySet()).as("operações").containsExactlyElementsOf(esperado.keySet());
        esperado.forEach((operacao, parametros) ->
                assertThat(obtido.get(operacao)).as("parâmetros de %s", operacao).isEqualTo(parametros));
    }

    @Test
    void oPortalServeOContratoRevisado() {
        ClienteDaApi.Resposta resposta = new ClienteDaApi(porta, null).get("/openapi/hospeda-v1.yaml");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("version: 1.4.0");
    }

    /** "GET /v1/reservas/{codigo}" -> {"path codigo (obrigatório)", ...}. */
    private static Map<String, Set<String>> operacoes(OpenAPI api, String prefixo) {
        Map<String, Set<String>> operacoes = new TreeMap<>();
        api.getPaths().forEach((caminho, item) -> {
            for (Map.Entry<PathItem.HttpMethod, Operation> op : item.readOperationsMap().entrySet()) {
                operacoes.put(op.getKey() + " " + prefixo + caminho, parametros(api, item, op.getValue()));
            }
        });
        return operacoes;
    }

    private static Set<String> parametros(OpenAPI api, PathItem item, Operation operacao) {
        Set<String> parametros = new TreeSet<>();
        for (List<Parameter> lista : java.util.Arrays.asList(item.getParameters(), operacao.getParameters())) {
            if (lista == null) {
                continue;
            }
            for (Parameter p : lista) {
                Parameter resolvido = resolver(api, p);
                String nome = "header".equals(resolvido.getIn())
                        ? resolvido.getName().toLowerCase(Locale.ROOT) : resolvido.getName();
                parametros.add(resolvido.getIn() + " " + nome
                        + (Boolean.TRUE.equals(resolvido.getRequired()) ? " (obrigatório)" : ""));
            }
        }
        return parametros;
    }

    private static Parameter resolver(OpenAPI api, Parameter p) {
        if (p.get$ref() == null) {
            return p;
        }
        String nome = p.get$ref().substring(p.get$ref().lastIndexOf('/') + 1);
        return Objects.requireNonNull(api.getComponents().getParameters().get(nome), p.get$ref());
    }

    private static String basePath(OpenAPI api) {
        return URI.create(api.getServers().getFirst().getUrl()).getPath();
    }
}
