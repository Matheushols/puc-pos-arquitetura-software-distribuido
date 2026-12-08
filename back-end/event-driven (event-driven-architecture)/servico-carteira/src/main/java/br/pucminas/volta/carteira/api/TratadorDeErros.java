package br.pucminas.volta.carteira.api;

import br.pucminas.volta.carteira.aplicacao.CadastroRecusadoException;
import br.pucminas.volta.carteira.aplicacao.EmailJaCadastradoException;
import br.pucminas.volta.carteira.aplicacao.RecursoNaoEncontradoException;
import br.pucminas.volta.carteira.aplicacao.WebhookNaoAutenticadoException;
import br.pucminas.volta.carteira.dominio.SaqueEmAndamentoException;
import br.pucminas.volta.carteira.dominio.SaqueRecusadoException;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Section 17, as Problem Details (RFC 9457). */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TratadorDeErros {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", e.getMessage());
    }

    @ExceptionHandler(SaqueRecusadoException.class)
    ProblemDetail saqueRecusado(SaqueRecusadoException e) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Saque recusado", e.getMessage());
    }

    @ExceptionHandler(SaqueEmAndamentoException.class)
    ProblemDetail saqueEmAndamento(SaqueEmAndamentoException e) {
        return problema(HttpStatus.CONFLICT, "Saque em andamento", e.getMessage());
    }

    @ExceptionHandler(CadastroRecusadoException.class)
    ProblemDetail cadastroRecusado(CadastroRecusadoException e) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Cadastro recusado", e.getMessage());
    }

    @ExceptionHandler(EmailJaCadastradoException.class)
    ProblemDetail emailJaCadastrado(EmailJaCadastradoException e) {
        return problema(HttpStatus.CONFLICT, "E-mail já cadastrado", e.getMessage());
    }

    @ExceptionHandler(WebhookNaoAutenticadoException.class)
    ProblemDetail naoAutenticado(WebhookNaoAutenticadoException e) {
        return problema(HttpStatus.UNAUTHORIZED, "Webhook não autenticado", e.getMessage());
    }

    @ExceptionHandler(JsonProcessingException.class)
    ProblemDetail corpoInvalido(JsonProcessingException e) {
        return problema(HttpStatus.BAD_REQUEST, "Corpo inválido", "O corpo não é um JSON válido para esta rota.");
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

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
