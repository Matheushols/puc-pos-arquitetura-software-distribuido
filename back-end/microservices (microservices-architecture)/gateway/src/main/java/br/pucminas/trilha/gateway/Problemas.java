package br.pucminas.trilha.gateway;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/** Writes errors of the entry API in Problem Details (RFC 9457), like the services do. */
final class Problemas {

    private Problemas() {
    }

    static Mono<Void> responder(ServerWebExchange troca, HttpStatus status, String titulo, String detalhe) {
        ServerHttpResponse resposta = troca.getResponse();
        resposta.setStatusCode(status);
        resposta.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        String corpo = """
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s","instance":"%s"}"""
                .formatted(json(titulo), status.value(), json(detalhe), json(troca.getRequest().getPath().value()));
        DataBuffer buffer = resposta.bufferFactory().wrap(corpo.getBytes(StandardCharsets.UTF_8));
        return resposta.writeWith(Mono.just(buffer));
    }

    private static String json(String texto) {
        return texto.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
