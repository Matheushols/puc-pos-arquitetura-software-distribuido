package br.pucminas.navalha;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.util.ArrayList;
import java.util.List;

/** The same Mailpit image as the Compose file, read through its HTTP API. */
public class Mailpit extends GenericContainer<Mailpit> {

    public record Mensagem(String para, String assunto, String id) {
    }

    public Mailpit() {
        super("axllent/mailpit:v1.21");
        withExposedPorts(1025, 8025);
        waitingFor(Wait.forHttp("/").forPort(8025));
    }

    public int portaSmtp() {
        return getMappedPort(1025);
    }

    public List<Mensagem> mensagens() {
        JsonNode resposta = api().get().uri("/api/v1/messages").retrieve().body(JsonNode.class);
        List<Mensagem> mensagens = new ArrayList<>();
        for (JsonNode m : resposta.path("messages")) {
            mensagens.add(new Mensagem(m.path("To").path(0).path("Address").asText(), m.path("Subject").asText(),
                    m.path("ID").asText()));
        }
        return mensagens;
    }

    public String html(String id) {
        return api().get().uri("/api/v1/message/{id}", id).retrieve().body(JsonNode.class).path("HTML").asText();
    }

    public void limpar() {
        api().delete().uri("/api/v1/messages").retrieve().toBodilessEntity();
    }

    private RestClient api() {
        return RestClient.create("http://" + getHost() + ":" + getMappedPort(8025));
    }
}
