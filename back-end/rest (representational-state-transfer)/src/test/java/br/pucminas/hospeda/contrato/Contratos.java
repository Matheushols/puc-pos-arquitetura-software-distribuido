package br.pucminas.hospeda.contrato;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.ParseOptions;

import java.nio.file.Path;

/** The contract files of section 11: the current one and the last published one. */
final class Contratos {

    static final Path ATUAL = Path.of("openapi", "hospeda-v1.yaml");
    static final Path ULTIMO_PUBLICADO = Path.of("openapi", "publicadas", "hospeda-v1-1.3.0.yaml");

    private Contratos() {
    }

    static OpenAPI ler(Path arquivo) {
        ParseOptions opcoes = new ParseOptions();
        opcoes.setResolve(false);
        OpenAPI api = new OpenAPIV3Parser().read(arquivo.toAbsolutePath().toString(), null, opcoes);
        if (api == null) {
            throw new IllegalStateException("Contrato inválido: " + arquivo);
        }
        return api;
    }
}
