package br.pucminas.trilha.notificacoes.envio;

import br.pucminas.trilha.notificacoes.dominio.Destinatario;
import br.pucminas.trilha.plataforma.http.ClienteInterno;
import br.pucminas.trilha.plataforma.http.FornecedorDeToken;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Events carry ids, never e-mails (section 6.2). The address is read from Keycloak with the service account, which
 * has only the view-users role of realm-management, and kept in memory: Notificações has no database.
 */
@Component
public class DiretorioDeUsuarios {

    private final RestClient http;
    private final Map<String, Destinatario> conhecidos = new ConcurrentHashMap<>();

    public DiretorioDeUsuarios(NotificacoesProperties propriedades, FornecedorDeToken token) {
        this.http = ClienteInterno.criar(propriedades.diretorioUrl(), propriedades.tempoLimite(), token);
    }

    /** A failure here goes back to the consumer, which retries and, in the end, sends the event to the DLQ. */
    public Destinatario buscar(String usuarioId) {
        return conhecidos.computeIfAbsent(usuarioId, id -> {
            JsonNode usuario = http.get().uri("/users/{id}", id).retrieve().body(JsonNode.class);
            String nome = usuario.path("firstName").asText(usuario.path("username").asText("aluno"));
            return new Destinatario(id, nome, usuario.path("email").asText());
        });
    }
}
