package br.pucminas.garagem.plataforma.identidade;

import java.util.Map;

import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;
import org.springframework.graphql.server.WebSocketGraphQlInterceptor;
import org.springframework.graphql.server.WebSocketGraphQlRequest;
import org.springframework.graphql.server.WebSocketSessionInfo;

import reactor.core.publisher.Mono;

/** Puts the {@link Identidade} in the GraphQL context, read from the headers or from the WebSocket handshake. */
public final class InterceptorDeIdentidade implements WebSocketGraphQlInterceptor {

    public static final String CHAVE = "identidade";

    @Override
    public Mono<Object> handleConnectionInitialization(WebSocketSessionInfo sessao, Map<String, Object> parametros) {
        sessao.getAttributes().put(CHAVE, CabecalhosInternos.ler(nome -> texto(parametros.get(nome))));
        return Mono.empty();
    }

    @Override
    public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest pedido, Chain cadeia) {
        Identidade identidade = identidadeDe(pedido);
        pedido.configureExecutionInput((entrada, construtor) ->
                construtor.graphQLContext(Map.of(CHAVE, identidade)).build());
        return cadeia.next(pedido);
    }

    private static Identidade identidadeDe(WebGraphQlRequest pedido) {
        if (pedido instanceof WebSocketGraphQlRequest porWebSocket) {
            Object daSessao = porWebSocket.getSessionInfo().getAttributes().get(CHAVE);
            return daSessao instanceof Identidade identidade ? identidade : Identidade.VISITANTE;
        }
        return CabecalhosInternos.ler(pedido.getHeaders()::getFirst);
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }
}
