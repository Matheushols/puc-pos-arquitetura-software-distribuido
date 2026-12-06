package br.pucminas.lastro.api;

import br.pucminas.lastro.aplicacao.excecao.ArquivoGrandeDemaisException;
import br.pucminas.lastro.aplicacao.excecao.ArquivoJaImportadoException;
import br.pucminas.lastro.aplicacao.excecao.FormatoNaoSuportadoException;
import br.pucminas.lastro.aplicacao.excecao.OrdemDeRegrasInvalidaException;
import br.pucminas.lastro.aplicacao.excecao.RecursoNaoEncontradoException;
import br.pucminas.lastro.aplicacao.excecao.TituloIncompativelException;
import br.pucminas.lastro.dominio.OperacaoInvalidaException;
import br.pucminas.lastro.dominio.TituloJaBaixadoException;
import br.pucminas.lastro.pipeline.filtros.ExtratoDeOutraContaException;
import br.pucminas.lastro.pipeline.filtros.ExtratoGrandeDemaisException;
import br.pucminas.lastro.pipeline.filtros.ExtratoInvalidoException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.NonNull;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.stream.Collectors;

/** The only place that decides HTTP status codes (section 15), always as Problem Details (RFC 9457). */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final Erro REQUISICAO_INVALIDA = new Erro("requisicao-invalida", "Requisição inválida");
    private static final Erro GRANDE_DEMAIS = new Erro("arquivo-grande-demais", "Arquivo grande demais");

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.NOT_FOUND, new Erro("recurso-nao-encontrado", "Recurso não encontrado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(ArquivoJaImportadoException.class)
    ProblemDetail jaImportado(ArquivoJaImportadoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, new Erro("arquivo-ja-importado", "Arquivo já importado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler({ArquivoGrandeDemaisException.class, ExtratoGrandeDemaisException.class})
    ProblemDetail grandeDemais(RuntimeException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.PAYLOAD_TOO_LARGE, GRANDE_DEMAIS, excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(FormatoNaoSuportadoException.class)
    ProblemDetail formatoNaoSuportado(FormatoNaoSuportadoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                new Erro("formato-nao-suportado", "Formato de extrato não suportado"), excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(ExtratoDeOutraContaException.class)
    ProblemDetail outraConta(ExtratoDeOutraContaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, new Erro("extrato-de-outra-conta", "Extrato de outra conta"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(ExtratoInvalidoException.class)
    ProblemDetail extratoInvalido(ExtratoInvalidoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, new Erro("extrato-invalido", "Extrato inválido"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(TituloIncompativelException.class)
    ProblemDetail tituloIncompativel(TituloIncompativelException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY,
                new Erro("titulo-incompativel", "Título incompatível com o lançamento"), excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(TituloJaBaixadoException.class)
    ProblemDetail tituloJaBaixado(TituloJaBaixadoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, new Erro("titulo-ja-baixado", "Título já baixado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(OperacaoInvalidaException.class)
    ProblemDetail operacaoInvalida(OperacaoInvalidaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT,
                new Erro("operacao-invalida", "Operação inválida para o status atual"), excecao.getMessage(), requisicao);
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    ProblemDetail conflito(Exception excecao, HttpServletRequest requisicao) {
        LOG.warn("Conflito de concorrência em {}: {}", requisicao.getRequestURI(), excecao.getClass().getSimpleName());
        return problema(HttpStatus.CONFLICT, new Erro("conflito-de-atualizacao", "Conflito de atualização"),
                "Outra operação alterou este registro ao mesmo tempo. Tente de novo.", requisicao);
    }

    @ExceptionHandler(OrdemDeRegrasInvalidaException.class)
    ProblemDetail ordemInvalida(OrdemDeRegrasInvalidaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA, excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                "O parâmetro %s tem um valor inválido.".formatted(excecao.getName()), requisicao);
    }

    /** Never echoes internals: the details stay in the log (section 15). */
    @ExceptionHandler(Exception.class)
    ProblemDetail erroInesperado(Exception excecao, HttpServletRequest requisicao) {
        LOG.error("Erro inesperado em {}", requisicao.getRequestURI(), excecao);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, new Erro("erro-interno", "Erro interno"),
                "Não foi possível concluir a operação.", requisicao);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(@NonNull MethodArgumentNotValidException excecao,
                                                                  @NonNull HttpHeaders headers,
                                                                  @NonNull HttpStatusCode status,
                                                                  @NonNull WebRequest requisicao) {
        String campos = excecao.getBindingResult().getFieldErrors().stream()
                .map(ApiExceptionHandler::descrever)
                .sorted()
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA, campos,
                servlet(requisicao)));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(@NonNull HttpMessageNotReadableException excecao,
                                                                  @NonNull HttpHeaders headers,
                                                                  @NonNull HttpStatusCode status,
                                                                  @NonNull WebRequest requisicao) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                "O corpo da requisição não é um JSON válido para este recurso.", servlet(requisicao)));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(@NonNull MissingServletRequestPartException excecao,
                                                                     @NonNull HttpHeaders headers,
                                                                     @NonNull HttpStatusCode status,
                                                                     @NonNull WebRequest requisicao) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                "Envie o extrato no campo %s.".formatted(excecao.getRequestPartName()), servlet(requisicao)));
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(@NonNull MaxUploadSizeExceededException excecao,
                                                                          @NonNull HttpHeaders headers,
                                                                          @NonNull HttpStatusCode status,
                                                                          @NonNull WebRequest requisicao) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(problema(HttpStatus.PAYLOAD_TOO_LARGE,
                GRANDE_DEMAIS, "O arquivo passa do limite de 5 MB.", servlet(requisicao)));
    }

    private static String descrever(FieldError erro) {
        return "%s: %s".formatted(erro.getField(), erro.getDefaultMessage());
    }

    private static HttpServletRequest servlet(WebRequest requisicao) {
        return ((ServletWebRequest) requisicao).getRequest();
    }

    private static ProblemDetail problema(HttpStatus status, Erro erro, String detalhe, HttpServletRequest requisicao) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create("/erros/" + erro.tipo()));
        problema.setTitle(erro.titulo());
        problema.setInstance(URI.create(requisicao.getRequestURI()));
        return problema;
    }

    private record Erro(String tipo, String titulo) {
    }
}
