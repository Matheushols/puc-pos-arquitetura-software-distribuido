package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.unidade.erro.ErroNegocio;
import com.hazelcast.core.HazelcastException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.stream.Collectors;

/** Problem Details (RFC 9457) with the types and titles of section 16. */
@RestControllerAdvice
public class TratadorErros {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorErros.class);

    @ExceptionHandler(ErroNegocio.class)
    ResponseEntity<ProblemDetail> negocio(ErroNegocio erro) {
        ProblemDetail problema = problema(erro.status(), erro.tipo(), erro.titulo(), erro.getMessage());
        erro.extras().forEach(problema::setProperty);
        ResponseEntity.BodyBuilder resposta = ResponseEntity.status(erro.status());
        if (erro.status() == HttpStatus.SERVICE_UNAVAILABLE) {
            resposta.header(HttpHeaders.RETRY_AFTER, "5");
        }
        return resposta.body(problema);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> invalido(MethodArgumentNotValidException erro) {
        String detalhe = erro.getBindingResult().getFieldErrors().stream()
                .map(campo -> campo.getField() + ": " + campo.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return ResponseEntity.unprocessableEntity()
                .body(problema(HttpStatus.UNPROCESSABLE_ENTITY, "pedido-invalido", "Pedido inválido", detalhe));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> ilegivel(HttpMessageNotReadableException erro) {
        return ResponseEntity.badRequest()
                .body(problema(HttpStatus.BAD_REQUEST, "corpo-ilegivel", "Corpo ilegível",
                        "O corpo da requisição não é um JSON válido para esta operação."));
    }

    /** A member fell in the middle of an operation (10.2): the app tries again with the same Idempotency-Key. */
    @ExceptionHandler(HazelcastException.class)
    ResponseEntity<ProblemDetail> grade(HazelcastException erro) {
        LOG.warn("Operação na grade falhou: {}", erro.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "1")
                .body(problema(HttpStatus.SERVICE_UNAVAILABLE, "grade-instavel", "Tente de novo",
                        "A grade de dados está se reorganizando. Tente de novo com a mesma Idempotency-Key."));
    }

    static ProblemDetail problema(HttpStatus status, String tipo, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create("/erros/" + tipo));
        problema.setTitle(titulo);
        return problema;
    }
}
