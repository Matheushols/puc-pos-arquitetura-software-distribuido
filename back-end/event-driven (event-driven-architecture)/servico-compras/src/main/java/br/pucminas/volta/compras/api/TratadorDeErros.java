package br.pucminas.volta.compras.api;

import br.pucminas.volta.compras.aplicacao.AvisoInvalidoException;
import br.pucminas.volta.compras.aplicacao.LimiteExcedidoException;
import br.pucminas.volta.compras.aplicacao.NaoAutenticadoException;
import br.pucminas.volta.compras.aplicacao.RecursoNaoEncontradoException;
import br.pucminas.volta.compras.dominio.TransicaoInvalidaException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Section 17, as Problem Details (RFC 9457). */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TratadorDeErros {

    @ExceptionHandler(NaoAutenticadoException.class)
    ProblemDetail naoAutenticado(NaoAutenticadoException e) {
        return problema(HttpStatus.UNAUTHORIZED, "Webhook não autenticado", e.getMessage());
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", e.getMessage());
    }

    @ExceptionHandler(TransicaoInvalidaException.class)
    ProblemDetail transicaoInvalida(TransicaoInvalidaException e) {
        return problema(HttpStatus.CONFLICT, "Compra já decidida", e.getMessage());
    }

    @ExceptionHandler(AvisoInvalidoException.class)
    ProblemDetail avisoInvalido(AvisoInvalidoException e) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Aviso inválido", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail dadosInvalidos(MethodArgumentNotValidException e) {
        String campos = e.getFieldErrors().stream()
                .map(erro -> erro.getField() + ": " + erro.getDefaultMessage())
                .sorted()
                .reduce((a, b) -> a + "; " + b)
                .orElse("Dados inválidos.");
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Dados inválidos", campos);
    }

    @ExceptionHandler(LimiteExcedidoException.class)
    ResponseEntity<ProblemDetail> limiteExcedido(LimiteExcedidoException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.segundosParaTentarDeNovo()))
                .body(problema(HttpStatus.TOO_MANY_REQUESTS, "Limite de requisições", e.getMessage()));
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
