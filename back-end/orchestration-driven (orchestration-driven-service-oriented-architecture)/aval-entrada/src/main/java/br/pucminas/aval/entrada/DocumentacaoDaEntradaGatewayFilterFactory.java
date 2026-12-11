package br.pucminas.aval.entrada;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyResponseBodyGatewayFilterFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;

/**
 * Makes a service's OpenAPI document usable from the Swagger UI of the entry API: the server becomes the entry API
 * itself (the service host is only reachable inside the network), the API key becomes the security scheme behind
 * "Authorize", the signature callback is marked as needing no key, and internal paths are dropped.
 */
@Component
public class DocumentacaoDaEntradaGatewayFilterFactory
        extends AbstractGatewayFilterFactory<DocumentacaoDaEntradaGatewayFilterFactory.Config> {

    static final String ESQUEMA = "chave";

    private final ModifyResponseBodyGatewayFilterFactory modificarResposta;
    private final ObjectMapper json = new ObjectMapper();

    public DocumentacaoDaEntradaGatewayFilterFactory(ModifyResponseBodyGatewayFilterFactory modificarResposta) {
        super(Config.class);
        this.modificarResposta = modificarResposta;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return modificarResposta.apply(new ModifyResponseBodyGatewayFilterFactory.Config()
                .setRewriteFunction(String.class, String.class,
                        (troca, documento) -> Mono.justOrEmpty(documento).map(this::ajustar)));
    }

    String ajustar(String documento) {
        try {
            ObjectNode raiz = (ObjectNode) json.readTree(documento);
            raiz.putArray("servers").addObject().put("url", "/").put("description", "API de entrada");
            ObjectNode esquema = raiz.with("components").with("securitySchemes").putObject(ESQUEMA);
            esquema.put("type", "apiKey").put("in", "header").put("name", "X-Api-Key")
                    .put("description", "Chave do app ou do painel (seção 17)");
            raiz.putArray("security").addObject().putArray(ESQUEMA);
            if (raiz.get("paths") instanceof ObjectNode caminhos) {
                raiz.set("paths", ajustarCaminhos(caminhos));
            }
            return json.writeValueAsString(raiz);
        } catch (IOException | ClassCastException e) {
            // A document that is not the expected JSON is passed on untouched rather than breaking the UI.
            return documento;
        }
    }

    private ObjectNode ajustarCaminhos(ObjectNode caminhos) {
        ObjectNode ajustados = json.createObjectNode();
        for (Iterator<Map.Entry<String, JsonNode>> it = caminhos.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> caminho = it.next();
            String publico = caminho.getKey();
            if (RotasPublicas.interna(publico)) {
                continue;
            }
            if (RotasPublicas.callback(publico) && caminho.getValue() instanceof ObjectNode operacoes) {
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
    }
}
