package br.pucminas.lastro.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Section 15 in the OpenAPI contract: every 4xx and 5xx answer is a Problem Details body (RFC 9457).
 * The controllers only declare which codes they answer; this customizer gives all of them the same schema,
 * because without it springdoc would document the error with the success body.
 */
@Component
class DocumentacaoDosErros implements OpenApiCustomizer {

    private static final String TIPO_PROBLEMA = "application/problem+json";
    private static final String ESQUEMA = "ProblemDetail";

    @Override
    public void customise(OpenAPI openApi) {
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        openApi.getComponents().addSchemas(ESQUEMA, esquemaDoProblema());
        if (openApi.getPaths() == null) {
            return;
        }
        Schema<?> referencia = new Schema<>().$ref("#/components/schemas/" + ESQUEMA);
        openApi.getPaths().values().stream()
                .flatMap(caminho -> caminho.readOperations().stream())
                .map(operacao -> operacao.getResponses())
                .filter(Objects::nonNull)
                .flatMap(respostas -> respostas.entrySet().stream())
                .filter(resposta -> ehErro(resposta.getKey()))
                .forEach(resposta -> documentar(resposta.getValue(), Integer.parseInt(resposta.getKey()), referencia));
    }

    /** Each error keeps its own example, so the 400 of one endpoint does not show the 409 of another. */
    private static void documentar(ApiResponse resposta, int status, Schema<?> referencia) {
        Map<String, Object> exemplo = new LinkedHashMap<>();
        exemplo.put("type", "/erros/...");
        exemplo.put("title", resposta.getDescription());
        exemplo.put("status", status);
        exemplo.put("detail", "Explicação do erro para quem chamou a API.");
        exemplo.put("instance", "/api/v1/...");
        resposta.setContent(new Content().addMediaType(TIPO_PROBLEMA,
                new MediaType().schema(referencia).example(exemplo)));
    }

    private static boolean ehErro(String codigo) {
        return codigo.startsWith("4") || codigo.startsWith("5");
    }

    private static Schema<?> esquemaDoProblema() {
        return new ObjectSchema()
                .description("Erro no formato Problem Details (RFC 9457)")
                .addProperty("type", new StringSchema().format("uri-reference")
                        .description("Identifica o tipo de erro, como /erros/arquivo-ja-importado"))
                .addProperty("title", new StringSchema().description("Resumo do tipo de erro"))
                .addProperty("status", new IntegerSchema().description("Código HTTP da resposta"))
                .addProperty("detail", new StringSchema().description("Explicação desta ocorrência"))
                .addProperty("instance", new StringSchema().format("uri-reference")
                        .description("Caminho da requisição que falhou"));
    }
}
