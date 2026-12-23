package br.coop.sol.assistente;

import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The only door to the language model. The instructions are files, versioned like the rest of the prompts. */
@Component
public class ModeloDeTexto {

    private final ChatModel modelo;

    ModeloDeTexto(ChatModel modelo) {
        this.modelo = modelo;
    }

    public String responder(String instrucoes, String pedido) {
        return chamar(instrucoes, pedido, null);
    }

    /** The server only generates tokens that fit the JSON schema. */
    public String responderEmJson(String instrucoes, String pedido, Object esquema) {
        return chamar(instrucoes, pedido, OllamaChatOptions.builder().format(esquema).build());
    }

    private String chamar(String instrucoes, String pedido, OllamaChatOptions opcoes) {
        var mensagens = new Prompt(List.of(new SystemMessage(ler(instrucoes)), new UserMessage(pedido)),
                opcoes);
        return modelo.call(mensagens).getResult().getOutput().getText();
    }

    private static String ler(String instrucoes) {
        try {
            return new ClassPathResource("instrucoes/" + instrucoes + ".txt")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }
}
