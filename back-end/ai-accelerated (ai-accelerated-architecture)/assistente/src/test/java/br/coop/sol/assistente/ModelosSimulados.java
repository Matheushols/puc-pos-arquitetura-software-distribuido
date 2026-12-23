package br.coop.sol.assistente;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** The real pgvector, and models that answer what the test says: the build needs neither Ollama nor its 5 GB. */
@TestConfiguration(proxyBeanMethods = false)
public class ModelosSimulados {

    private static final int DIMENSOES = 768;

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> vetores() {
        return new PostgreSQLContainer<>(
                DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));
    }

    @Bean
    ModeloRoteirizado modeloRoteirizado() {
        return new ModeloRoteirizado();
    }

    @Bean
    EmbeddingModel modeloDeEmbeddings() {
        return new PalavrasEmVetor();
    }

    public static class ModeloRoteirizado implements ChatModel {

        private final AtomicReference<String> resposta = new AtomicReference<>("");
        private final AtomicReference<String> pedido = new AtomicReference<>();

        public void vaiResponder(String texto) {
            resposta.set(texto);
            pedido.set(null);
        }

        /** The last prompt, or null when the model was not called. */
        public String pedidoRecebido() {
            return pedido.get();
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            pedido.set(prompt.getContents());
            return new ChatResponse(List.of(new Generation(new AssistantMessage(resposta.get()))));
        }
    }

    /** Texts with words in common have close vectors. */
    private static class PalavrasEmVetor implements EmbeddingModel {

        @Override
        public EmbeddingResponse call(EmbeddingRequest pedido) {
            List<Embedding> vetores = new ArrayList<>();
            for (String texto : pedido.getInstructions()) {
                vetores.add(new Embedding(vetor(texto), vetores.size()));
            }
            return new EmbeddingResponse(vetores);
        }

        @Override
        public float[] embed(Document documento) {
            return vetor(documento.getText());
        }

        private static float[] vetor(String texto) {
            float[] vetor = new float[DIMENSOES];
            vetor[0] = 0.01f;
            for (String palavra : texto.toLowerCase().split("[^\\p{L}\\d]+")) {
                vetor[Math.floorMod(palavra.hashCode(), DIMENSOES)]++;
            }
            return vetor;
        }
    }
}
