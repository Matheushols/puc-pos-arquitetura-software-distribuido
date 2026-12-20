package br.pucminas.balcao.pagamentos.eventos;

import au.com.dius.pact.consumer.dsl.DslPart;
import au.com.dius.pact.consumer.dsl.LambdaDsl;
import au.com.dius.pact.consumer.dsl.LambdaDslObject;
import au.com.dius.pact.core.model.messaging.Message;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** The envelope of section 13.2 in the contracts, read and written by the real classes of this service. */
final class EventosDeContrato {

    static final UUID PEDIDO = UUID.fromString("3f0c1d52-6a53-4c0e-9d0f-5a1b7c2e8f10");
    static final String INSTANTE = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    /** Configured as Spring Boot configures the one of the application. */
    static final ObjectMapper JSON = Jackson2ObjectMapperBuilder.json()
            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();

    private static final UUID EVENTO = UUID.fromString("0192d6f0-7c1a-7b3e-8a44-1f2e3d4c5b6a");

    private EventosDeContrato() {
    }

    static DslPart evento(String tipo, Consumer<LambdaDslObject> dados) {
        return LambdaDsl.newJsonBody(envelope -> {
            envelope.uuid("id", EVENTO);
            envelope.stringValue("type", tipo);
            envelope.uuid("subject", PEDIDO);
            envelope.stringMatcher("time", INSTANTE, "2027-03-15T13:03:14Z");
            envelope.object("data", dados);
        }).build();
    }

    static void entregar(List<Message> mensagens, Consumer<String> ouvinte) {
        mensagens.forEach(mensagem -> ouvinte.accept(new String(mensagem.contentsAsBytes(), StandardCharsets.UTF_8)));
    }

    /** As if every event arrived for the first time. */
    static Processados processados() {
        Processados processados = mock(Processados.class);
        doAnswer(chamada -> {
            chamada.<Runnable>getArgument(1).run();
            return null;
        }).when(processados).umaVez(any(), any());
        return processados;
    }

    /** The message exactly as the outbox writes it. */
    static String publicado(Object dados) {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        new Outbox(jdbc, JSON, Clock.systemUTC()).publicar(PEDIDO, dados, null);
        ArgumentCaptor<Object[]> colunas = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(anyString(), colunas.capture());
        return (String) colunas.getValue()[4];
    }
}
