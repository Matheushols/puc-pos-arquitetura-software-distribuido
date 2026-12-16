package br.pucminas.hospeda.api.erros;

import br.pucminas.hospeda.dominio.AlteracaoNaoPermitida;
import br.pucminas.hospeda.dominio.CapacidadeExcedida;
import br.pucminas.hospeda.dominio.ForaDoEscopo;
import br.pucminas.hospeda.dominio.MinimoDeNoitesNaoAtingido;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.dominio.RequisicaoInvalida;
import br.pucminas.hospeda.dominio.SemDisponibilidade;
import br.pucminas.hospeda.dominio.TransicaoNaoPermitida;
import br.pucminas.hospeda.dominio.VersaoDesatualizada;
import br.pucminas.hospeda.webhooks.UrlNaoPermitida;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.List;
import java.util.Map;

/** Section 18: rule violations and framework errors become Problem Details with a documented type. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final Problemas problemas;

    ApiExceptionHandler(Problemas problemas) {
        this.problemas = problemas;
    }

    @ExceptionHandler(RequisicaoInvalida.class)
    ResponseEntity<ProblemDetail> invalida(RequisicaoInvalida e, HttpServletRequest req) {
        return resposta(TipoDeProblema.REQUISICAO_INVALIDA, e.getMessage(), req);
    }

    @ExceptionHandler(ForaDoEscopo.class)
    ResponseEntity<ProblemDetail> foraDoEscopo(ForaDoEscopo e, HttpServletRequest req) {
        return resposta(TipoDeProblema.FORA_DO_ESCOPO, e.getMessage(), req);
    }

    @ExceptionHandler(RecursoInexistente.class)
    ResponseEntity<ProblemDetail> inexistente(RecursoInexistente e, HttpServletRequest req) {
        return resposta(TipoDeProblema.RECURSO_INEXISTENTE, e.getMessage(), req);
    }

    @ExceptionHandler(SemDisponibilidade.class)
    ResponseEntity<ProblemDetail> semDisponibilidade(SemDisponibilidade e, HttpServletRequest req) {
        ProblemDetail problema = problemas.criar(TipoDeProblema.SEM_DISPONIBILIDADE, e.getMessage(), req);
        problema.setProperty("alternativas", e.alternativas());
        return ResponseEntity.status(problema.getStatus()).body(problema);
    }

    @ExceptionHandler(VersaoDesatualizada.class)
    ResponseEntity<ProblemDetail> versaoDesatualizada(VersaoDesatualizada e, HttpServletRequest req) {
        ProblemDetail problema = problemas.criar(TipoDeProblema.VERSAO_DESATUALIZADA, e.getMessage(), req);
        return ResponseEntity.status(problema.getStatus()).eTag("\"v" + e.versaoAtual() + "\"").body(problema);
    }

    @ExceptionHandler(MinimoDeNoitesNaoAtingido.class)
    ResponseEntity<ProblemDetail> minimoNoites(MinimoDeNoitesNaoAtingido e, HttpServletRequest req) {
        ProblemDetail problema = problemas.criar(TipoDeProblema.MINIMO_DE_NOITES, e.getMessage(), req);
        problema.setProperty("minimoNoites", e.minimoNoites());
        return ResponseEntity.status(problema.getStatus()).body(problema);
    }

    @ExceptionHandler(AlteracaoNaoPermitida.class)
    ResponseEntity<ProblemDetail> alteracao(AlteracaoNaoPermitida e, HttpServletRequest req) {
        ProblemDetail problema = problemas.criar(TipoDeProblema.ALTERACAO_NAO_PERMITIDA, e.getMessage(), req);
        problema.setProperty("campos", e.campos().stream().sorted().toList());
        return ResponseEntity.status(problema.getStatus()).body(problema);
    }

    @ExceptionHandler(CapacidadeExcedida.class)
    ResponseEntity<ProblemDetail> capacidade(CapacidadeExcedida e, HttpServletRequest req) {
        return resposta(TipoDeProblema.CAPACIDADE_EXCEDIDA, e.getMessage(), req);
    }

    @ExceptionHandler(TransicaoNaoPermitida.class)
    ResponseEntity<ProblemDetail> transicao(TransicaoNaoPermitida e, HttpServletRequest req) {
        return resposta(TipoDeProblema.TRANSICAO_NAO_PERMITIDA, e.getMessage(), req);
    }

    @ExceptionHandler(UrlNaoPermitida.class)
    ResponseEntity<ProblemDetail> url(UrlNaoPermitida e, HttpServletRequest req) {
        return resposta(TipoDeProblema.URL_NAO_PERMITIDA, e.getMessage(), req);
    }

    @ExceptionHandler(PrecondicaoObrigatoria.class)
    ResponseEntity<ProblemDetail> precondicao(PrecondicaoObrigatoria e, HttpServletRequest req) {
        return resposta(TipoDeProblema.PRECONDICAO_OBRIGATORIA, e.getMessage(), req);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> inesperado(Exception e, HttpServletRequest req) {
        log.error("Erro inesperado em {} {}", req.getMethod(), req.getRequestURI(), e);
        return resposta(TipoDeProblema.ERRO_INTERNO,
                "Erro inesperado. Informe o cabeçalho X-Request-Id ao suporte.", req);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problema = e.getBody();
        List<Map<String, String>> erros = e.getBindingResult().getFieldErrors().stream()
                .map(erro -> Map.of("campo", erro.getField(),
                        "mensagem", String.valueOf(erro.getDefaultMessage())))
                .toList();
        problema.setDetail("Há campos inválidos na requisição.");
        problema.setProperty("erros", erros);
        return handleExceptionInternal(e, problema, headers, status, request);
    }

    /** The framework's own errors (malformed JSON, missing parameter, unknown route) get a documented type too. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, @Nullable Object corpo,
                                                             HttpHeaders headers, HttpStatusCode status,
                                                             WebRequest request) {
        if (corpo == null && e instanceof ErrorResponse erro) {
            corpo = erro.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
        }
        if (corpo instanceof ProblemDetail problema) {
            TipoDeProblema tipo = tipoPorStatus(status);
            HttpServletRequest req = ((NativeWebRequest) request).getNativeRequest(HttpServletRequest.class);
            ProblemDetail base = problemas.criar(tipo, problema.getDetail(), req);
            problema.setType(base.getType());
            problema.setTitle(tipo.titulo());
            problema.setInstance(req == null ? null : URI.create(req.getRequestURI()));
        }
        return super.handleExceptionInternal(e, corpo, headers, status, request);
    }

    private static TipoDeProblema tipoPorStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> TipoDeProblema.REQUISICAO_INVALIDA;
            case 404 -> TipoDeProblema.RECURSO_INEXISTENTE;
            case 405 -> TipoDeProblema.METODO_NAO_SUPORTADO;
            case 415 -> TipoDeProblema.MIDIA_NAO_SUPORTADA;
            case 503 -> TipoDeProblema.INDISPONIVEL_TEMPORARIAMENTE;
            default -> status.is4xxClientError() ? TipoDeProblema.REQUISICAO_INVALIDA : TipoDeProblema.ERRO_INTERNO;
        };
    }

    private ResponseEntity<ProblemDetail> resposta(TipoDeProblema tipo, String detalhe, HttpServletRequest req) {
        ProblemDetail problema = problemas.criar(tipo, detalhe, req);
        return ResponseEntity.status(problema.getStatus()).body(problema);
    }
}
