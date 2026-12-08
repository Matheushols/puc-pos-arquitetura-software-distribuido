package br.pucminas.pulso.entrada;

import io.netty.channel.ConnectTimeoutException;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

/**
 * Section 16: a service that is down answers 503 for its own routes only; the others keep working.
 * Every other error also leaves as Problem Details, without internals.
 */
@Component
@Order(-2)
public class ServicoIndisponivelHandler implements ErrorWebExceptionHandler {

    @Override
    public Mono<Void> handle(ServerWebExchange troca, Throwable erro) {
        if (troca.getResponse().isCommitted()) {
            return Mono.error(erro);
        }
        if (servicoFora(erro)) {
            return Problemas.responder(troca, HttpStatus.SERVICE_UNAVAILABLE, "Serviço indisponível",
                    "O serviço responsável por esta rota não respondeu. Os demais continuam funcionando.");
        }
        if (erro instanceof ResponseStatusException status) {
            HttpStatus http = HttpStatus.valueOf(status.getStatusCode().value());
            return Problemas.responder(troca, http, http.getReasonPhrase(), "Rota não disponível na API de entrada.");
        }
        return Problemas.responder(troca, HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
                "Não foi possível concluir a operação.");
    }

    private static boolean servicoFora(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            // In Docker Compose a stopped container also disappears from DNS, hence UnknownHostException.
            if (causa instanceof ConnectException || causa instanceof ConnectTimeoutException
                    || causa instanceof TimeoutException || causa instanceof UnknownHostException) {
                return true;
            }
        }
        return false;
    }
}
