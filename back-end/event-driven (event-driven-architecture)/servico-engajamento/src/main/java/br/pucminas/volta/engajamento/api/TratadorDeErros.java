package br.pucminas.volta.engajamento.api;

import br.pucminas.volta.engajamento.aplicacao.PerfilNaoEncontradoException;
import br.pucminas.volta.engajamento.aplicacao.RankingIndisponivelException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Section 17, as Problem Details (RFC 9457). */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TratadorDeErros {

    @ExceptionHandler(PerfilNaoEncontradoException.class)
    ProblemDetail naoEncontrado(PerfilNaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", e.getMessage());
    }

    @ExceptionHandler(RankingIndisponivelException.class)
    ProblemDetail rankingIndisponivel(RankingIndisponivelException e) {
        return problema(HttpStatus.SERVICE_UNAVAILABLE, "Ranking indisponível", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException e) {
        return problema(HttpStatus.BAD_REQUEST, "Parâmetro inválido",
                "O valor '" + e.getValue() + "' não serve para " + e.getName() + " (mês no formato aaaa-mm).");
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
