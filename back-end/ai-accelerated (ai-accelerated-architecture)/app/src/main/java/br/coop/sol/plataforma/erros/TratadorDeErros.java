package br.coop.sol.plataforma.erros;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.stream.Collectors;

@RestControllerAdvice
class TratadorDeErros extends ResponseEntityExceptionHandler {

    @ExceptionHandler
    ProblemDetail regraViolada(RegraViolada erro) {
        return problema(switch (erro.natureza()) {
            case DADOS_INVALIDOS -> HttpStatus.UNPROCESSABLE_ENTITY;
            case NAO_ENCONTRADO -> HttpStatus.NOT_FOUND;
            case CONFLITO -> HttpStatus.CONFLICT;
            case PROIBIDO -> HttpStatus.FORBIDDEN;
        }, erro.tipo(), erro.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException erro,
                                                                  HttpHeaders cabecalhos, HttpStatusCode status,
                                                                  WebRequest pedido) {
        String campos = erro.getBindingResult().getFieldErrors().stream()
                .map(campo -> campo.getField() + ": " + campo.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "formato-invalido", campos));
    }

    private static ProblemDetail problema(HttpStatus status, String tipo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create("/erros/" + tipo));
        return problema;
    }
}
