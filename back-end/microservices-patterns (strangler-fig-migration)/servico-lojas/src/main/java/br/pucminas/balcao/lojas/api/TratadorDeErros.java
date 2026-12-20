package br.pucminas.balcao.lojas.api;

import br.pucminas.balcao.lojas.separacao.PedidoNaoEncontradoException;
import br.pucminas.balcao.lojas.separacao.RetiradaRecusadaException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

/** Section 19, as Problem Details (RFC 9457). */
@RestControllerAdvice
class TratadorDeErros {

    @ExceptionHandler
    ProblemDetail naoEncontrado(PedidoNaoEncontradoException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, erro.getMessage());
    }

    @ExceptionHandler
    ProblemDetail recusada(RetiradaRecusadaException erro) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, erro.getMessage());
        problema.setType(URI.create("/problemas/" + erro.tipo()));
        if (erro.valor() != null) {
            problema.setProperty("valor", erro.valor());
        }
        return problema;
    }
}
