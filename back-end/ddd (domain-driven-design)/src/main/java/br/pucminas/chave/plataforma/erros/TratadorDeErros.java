package br.pucminas.chave.plataforma.erros;

import br.pucminas.chave.comum.ExcecaoDeDominio;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.util.stream.Collectors;

/**
 * Section 19: domain exceptions become Problem Details (RFC 9457). The type is the rule's name in the ubiquitous
 * language, such as {@code /erros/reajuste-antes-de-um-ano}.
 */
@RestControllerAdvice
class TratadorDeErros {

    @ExceptionHandler(ExcecaoDeDominio.class)
    ProblemDetail regraDeDominio(ExcecaoDeDominio excecao) {
        return problema(status(excecao.natureza()), excecao.nomeDaRegra(), excecao.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail concorrencia(OptimisticLockingFailureException excecao) {
        return problema(HttpStatus.CONFLICT, "alteracao-concorrente",
                "Outra pessoa alterou este registro ao mesmo tempo. Consulte de novo e repita.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validacao(MethodArgumentNotValidException excecao) {
        String campos = excecao.getBindingResult().getFieldErrors().stream()
                .map(erro -> erro.getField() + ": " + erro.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return problema(HttpStatus.BAD_REQUEST, "formato-invalido", campos);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            IllegalArgumentException.class})
    ProblemDetail formato(Exception excecao) {
        String detalhe = excecao instanceof IllegalArgumentException ? excecao.getMessage()
                : "Corpo ou parâmetro em formato inválido";
        return problema(HttpStatus.BAD_REQUEST, "formato-invalido", detalhe);
    }

    private static HttpStatus status(ExcecaoDeDominio.Natureza natureza) {
        return switch (natureza) {
            case REGRA_VIOLADA -> HttpStatus.UNPROCESSABLE_ENTITY;
            case CONFLITO -> HttpStatus.CONFLICT;
            case EXPIRADA -> HttpStatus.GONE;
            case NAO_ENCONTRADA -> HttpStatus.NOT_FOUND;
            case PROIBIDA -> HttpStatus.FORBIDDEN;
        };
    }

    private static ProblemDetail problema(HttpStatus status, String regra, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create("/erros/" + regra));
        problema.setTitle(regra);
        return problema;
    }
}
