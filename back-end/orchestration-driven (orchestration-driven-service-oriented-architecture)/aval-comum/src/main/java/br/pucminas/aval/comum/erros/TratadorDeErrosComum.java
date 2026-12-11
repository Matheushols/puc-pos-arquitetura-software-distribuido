package br.pucminas.aval.comum.erros;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Section 16, as Problem Details (RFC 9457), the same in every service. */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class TratadorDeErrosComum {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErrosComum.class);

    @ExceptionHandler(NaoEncontradoException.class)
    ProblemDetail naoEncontrado(NaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", e.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException e) {
        return problema(HttpStatus.CONFLICT, "Conflito", e.getMessage());
    }

    @ExceptionHandler(RegraVioladaException.class)
    ProblemDetail regraViolada(RegraVioladaException e) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Regra de negócio", e.getMessage());
    }

    @ExceptionHandler(AcessoNegadoException.class)
    ProblemDetail acessoNegado(AcessoNegadoException e) {
        return problema(HttpStatus.FORBIDDEN, "Acesso negado", e.getMessage());
    }

    @ExceptionHandler(IndisponivelException.class)
    ProblemDetail indisponivel(IndisponivelException e) {
        LOG.warn("Dependência indisponível: {}", e.getMessage());
        return problema(HttpStatus.SERVICE_UNAVAILABLE, "Serviço indisponível", e.getMessage());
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

    @ExceptionHandler({HttpMessageNotReadableException.class, JsonProcessingException.class,
            MethodArgumentTypeMismatchException.class})
    ProblemDetail corpoInvalido(Exception e) {
        return problema(HttpStatus.BAD_REQUEST, "Requisição inválida", "O corpo ou um parâmetro não está no formato esperado.");
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ProblemDetail semCabecalho(MissingRequestHeaderException e) {
        return problema(HttpStatus.BAD_REQUEST, "Cabeçalho ausente", "Falta o cabeçalho " + e.getHeaderName() + ".");
    }

    public static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
