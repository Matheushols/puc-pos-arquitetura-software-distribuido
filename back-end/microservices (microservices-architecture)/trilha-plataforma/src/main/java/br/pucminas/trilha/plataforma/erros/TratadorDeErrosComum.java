package br.pucminas.trilha.plataforma.erros;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Every error leaves as Problem Details (RFC 9457), one of the mandatory standards of section 11.1.
 * Validation and framework errors come from the parent class; nothing internal reaches the client.
 */
@RestControllerAdvice
public class TratadorDeErrosComum extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErrosComum.class);

    @ExceptionHandler(RegraVioladaException.class)
    ProblemDetail regraViolada(RegraVioladaException erro) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Regra de negócio violada", erro.getMessage());
    }

    @ExceptionHandler(AcessoNegadoException.class)
    ProblemDetail acessoNegado(AcessoNegadoException erro) {
        return problema(HttpStatus.FORBIDDEN, "Acesso negado", erro.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail acessoNegadoPeloSpring(AccessDeniedException erro) {
        return problema(HttpStatus.FORBIDDEN, "Acesso negado", "O perfil do usuário não permite esta operação.");
    }

    @ExceptionHandler(NaoEncontradoException.class)
    ProblemDetail naoEncontrado(NaoEncontradoException erro) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", erro.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException erro) {
        return problema(HttpStatus.CONFLICT, "Conflito", erro.getMessage());
    }

    @ExceptionHandler(IndisponivelException.class)
    ResponseEntity<ProblemDetail> indisponivel(IndisponivelException erro) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(erro.tenteEm().toSeconds()))
                .body(problema(HttpStatus.SERVICE_UNAVAILABLE, "Indisponível no momento", erro.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail argumentoInvalido(IllegalArgumentException erro) {
        return problema(HttpStatus.BAD_REQUEST, "Requisição inválida", erro.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception erro) {
        LOG.error("Erro não tratado.", erro);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Não foi possível concluir a operação.");
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
