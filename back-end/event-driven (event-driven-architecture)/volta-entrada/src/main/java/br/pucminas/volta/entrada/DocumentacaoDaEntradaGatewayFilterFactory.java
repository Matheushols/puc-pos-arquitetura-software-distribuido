package br.pucminas.volta.entrada;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyResponseBodyGatewayFilterFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Makes a service's OpenAPI document usable from the Swagger UI of the entry API: the server becomes the entry API
 * itself (the service host is only reachable inside the network), the API key becomes the security scheme behind
 * "Authorize", webhooks are marked as needing no key, and the DLQ paths get the service prefix the entry API uses.
 */
@Component
public class DocumentacaoDaEntradaGatewayFilterFactory
        extends AbstractGatewayFilterFactory<DocumentacaoDaEntradaGatewayFilterFactory.Config> {

    static final String ESQUEMA = "chave";
    private static final String PREFIXO_DLQ = "/api/v1/admin/dlq/";

    private final ModifyResponseBodyGatewayFilterFactory modificarResposta;
    private final ObjectMapper json = new ObjectMapper();

    public DocumentacaoDaEntradaGatewayFilterFactory(ModifyResponseBodyGatewayFilterFactory modificarResposta) {
        super(Config.class);
        this.modificarResposta = modificarResposta;
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return List.of("servico");
    }

    @Override
    public GatewayFilter apply(Config config) {
        return modificarResposta.apply(new ModifyResponseBodyGatewayFilterFactory.Config()
                .setRewriteFunction(String.class, String.class,
                        (troca, documento) -> Mono.justOrEmpty(documento).map(d -> ajustar(d, config.servico))));
    }

    String ajustar(String documento, String servico) {
        try {
            ObjectNode raiz = (ObjectNode) json.readTree(documento);
            raiz.putArray("servers").addObject().put("url", "/").put("description", "API de entrada");
            ObjectNode esquema = raiz.with("components").with("securitySchemes").putObject(ESQUEMA);
            esquema.put("type", "apiKey").put("in", "header").put("name", "X-Api-Key")
                    .put("description", "Chave do app ou do painel (seção 18)");
            raiz.putArray("security").addObject().putArray(ESQUEMA);
            if (raiz.get("paths") instanceof ObjectNode caminhos) {
                raiz.set("paths", ajustarCaminhos(caminhos, servico));
            }
            return json.writeValueAsString(raiz);
        } catch (IOException | ClassCastException e) {
            // A document that is not the expected JSON is passed on untouched rather than breaking the UI.
            return documento;
        }
    }

    private ObjectNode ajustarCaminhos(ObjectNode caminhos, String servico) {
        ObjectNode ajustados = json.createObjectNode();
        for (Iterator<Map.Entry<String, JsonNode>> it = caminhos.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> caminho = it.next();
            String publico = caminho.getKey().startsWith(PREFIXO_DLQ)
                    ? "/api/v1/admin/" + servico + "/dlq/" + caminho.getKey().substring(PREFIXO_DLQ.length())
                    : caminho.getKey();
            if (RotasPublicas.webhook(publico.replaceAll("\\{[^}]+}", "x")) && caminho.getValue() instanceof ObjectNode operacoes) {
                operacoes.forEach(operacao -> {
                    if (operacao instanceof ObjectNode o) {
                        o.putArray("security");
                    }
                });
            }
            ajustados.set(publico, caminho.getValue());
        }
        return ajustados;
    }

    public static class Config {
        private String servico;

        public String getServico() {
            return servico;
        }

        public void setServico(String servico) {
            this.servico = servico;
        }
    }
}
