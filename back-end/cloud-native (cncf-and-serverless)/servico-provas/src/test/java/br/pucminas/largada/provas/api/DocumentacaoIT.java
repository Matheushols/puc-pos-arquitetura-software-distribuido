package br.pucminas.largada.provas.api;

import br.pucminas.largada.plataforma.teste.Infraestrutura;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** The documentation must live under the public route, the only prefix the entrance forwards to Provas. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DocumentacaoIT {

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrar(registro);
    }

    @LocalServerPort
    int porta;

    @Autowired
    ObjectMapper json;

    final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();

    HttpResponse<String> buscar(String caminho) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void documento_fica_sob_a_rota_publica_com_a_chave_de_canal() throws Exception {
        var resposta = buscar("/api/provas/v3/api-docs");

        assertThat(resposta.statusCode()).isEqualTo(200);
        JsonNode documento = json.readTree(resposta.body());
        assertThat(documento.at("/info/title").asText()).isEqualTo("Largada: provas");
        assertThat(documento.at("/components/securitySchemes/chave-de-canal/name").asText()).isEqualTo("X-Chave");
        assertThat(documento.path("paths").fieldNames()).toIterable()
                .isNotEmpty().allMatch(caminho -> caminho.startsWith("/api/"));
    }

    @Test
    void pagina_do_swagger_abre_sob_a_rota_publica_e_lista_todos_os_servicos() throws Exception {
        var pagina = buscar("/api/provas/swagger-ui.html");
        var configuracao = buscar("/api/provas/v3/api-docs/swagger-config");

        assertThat(pagina.statusCode()).isEqualTo(200);
        assertThat(pagina.uri().getPath()).startsWith("/api/provas/");
        assertThat(pagina.body()).contains("swagger-ui");
        assertThat(json.readTree(configuracao.body()).path("urls")).hasSize(6);
    }
}
