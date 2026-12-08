package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.api.WebhookPagamentoController.AvisoInvalidoException;
import br.pucminas.pulso.financeiro.negocio.ServicoRelatorio.PeriodoInvalidoException;
import br.pucminas.pulso.financeiro.negocio.erros.AssinaturaInvalidaException;
import br.pucminas.pulso.financeiro.negocio.erros.PagamentoNaoPermitidoException;
import br.pucminas.pulso.financeiro.negocio.erros.RecursoNaoEncontradoException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.stream.Collectors;

/** Section 16, in Problem Details (RFC 9457). The only place that decides HTTP status codes. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String REQUISICAO_INVALIDA = "Requisição inválida";

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RuntimeException e, HttpServletRequest requisicao) {
        return problema(HttpStatus.NOT_FOUND, "Recurso não encontrado", e.getMessage(), requisicao);
    }

    @ExceptionHandler(PagamentoNaoPermitidoException.class)
    ProblemDetail pagamentoNaoPermitido(RuntimeException e, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Pagamento não permitido", e.getMessage(), requisicao);
    }

    /** T27: a forged or replayed notice. The detail does not say which check failed. */
    @ExceptionHandler(AssinaturaInvalidaException.class)
    ProblemDetail assinaturaInvalida(RuntimeException e, HttpServletRequest requisicao) {
        LOG.warn("Aviso de pagamento recusado: {}", e.getMessage());
        return problema(HttpStatus.UNAUTHORIZED, "Não autenticado", "Assinatura do aviso ausente, inválida ou expirada.",
                requisicao);
    }

    @ExceptionHandler({AvisoInvalidoException.class, PeriodoInvalidoException.class})
    ProblemDetail avisoInvalido(RuntimeException e, HttpServletRequest requisicao) {
        return problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA, e.getMessage(), requisicao);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException e, HttpServletRequest requisicao) {
        return problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                "O parâmetro %s tem um valor inválido.".formatted(e.getName()), requisicao);
    }

    /** Never echoes internals: the details stay in the server log (section 17). */
    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception e, HttpServletRequest requisicao) {
        LOG.error("Erro inesperado em {}", requisicao.getRequestURI(), e);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Não foi possível concluir a operação.",
                requisicao);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(@NonNull MethodArgumentNotValidException e,
                                                                  @NonNull HttpHeaders headers,
                                                                  @NonNull HttpStatusCode status,
                                                                  @NonNull WebRequest requisicao) {
        String campos = e.getBindingResult().getFieldErrors().stream()
                .map(erro -> erro.getField() + ": " + erro.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA, campos,
                ((ServletWebRequest) requisicao).getRequest()));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(@NonNull HttpMessageNotReadableException e,
                                                                  @NonNull HttpHeaders headers,
                                                                  @NonNull HttpStatusCode status,
                                                                  @NonNull WebRequest requisicao) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                "O corpo da requisição não é um JSON válido para este recurso.",
                ((ServletWebRequest) requisicao).getRequest()));
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe,
                                          HttpServletRequest requisicao) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        problema.setInstance(URI.create(requisicao.getRequestURI()));
        return problema;
    }
}
