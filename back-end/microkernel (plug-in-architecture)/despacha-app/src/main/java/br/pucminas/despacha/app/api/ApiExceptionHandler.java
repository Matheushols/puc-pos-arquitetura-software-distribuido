package br.pucminas.despacha.app.api;

import br.pucminas.despacha.nucleo.erros.CepNaoEncontradoException;
import br.pucminas.despacha.nucleo.erros.ConfiguracaoDePluginInvalidaException;
import br.pucminas.despacha.nucleo.erros.CotacaoExpiradaException;
import br.pucminas.despacha.nucleo.erros.CotacaoJaUtilizadaException;
import br.pucminas.despacha.nucleo.erros.EnvioJaCanceladoException;
import br.pucminas.despacha.nucleo.erros.LojaJaCadastradaException;
import br.pucminas.despacha.nucleo.erros.LojaSemTransportadorasException;
import br.pucminas.despacha.nucleo.erros.NenhumaTransportadoraAtendeException;
import br.pucminas.despacha.nucleo.erros.PacoteForaDosLimitesException;
import br.pucminas.despacha.nucleo.erros.PluginNaoInstaladoException;
import br.pucminas.despacha.nucleo.erros.RecursoNaoEncontradoException;
import br.pucminas.despacha.nucleo.erros.TransportadoraIndisponivelException;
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
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.stream.Collectors;

/** The only place that decides HTTP status codes (section 16), always as Problem Details (RFC 9457). */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final Erro REQUISICAO_INVALIDA = new Erro("requisicao-invalida", "Requisição inválida");

    @ExceptionHandler(PacoteForaDosLimitesException.class)
    ProblemDetail pacoteForaDosLimites(PacoteForaDosLimitesException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, new Erro("pacote-fora-dos-limites", "Pacote fora dos limites"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(CepNaoEncontradoException.class)
    ProblemDetail cepNaoEncontrado(CepNaoEncontradoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, new Erro("cep-nao-encontrado", "CEP não encontrado"),
                excecao.getMessage(), requisicao);
    }

    /** RN16: the detail lists each carrier's reason; the list also goes as the "motivos" extension. */
    @ExceptionHandler(NenhumaTransportadoraAtendeException.class)
    ProblemDetail nenhumaAtende(NenhumaTransportadoraAtendeException excecao, HttpServletRequest requisicao) {
        ProblemDetail problema = problema(HttpStatus.UNPROCESSABLE_ENTITY,
                new Erro("nenhuma-transportadora-atende", "Nenhuma transportadora atende"), excecao.getMessage(), requisicao);
        problema.setProperty("motivos", excecao.motivos());
        return problema;
    }

    @ExceptionHandler(LojaSemTransportadorasException.class)
    ProblemDetail lojaSemTransportadoras(LojaSemTransportadorasException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY,
                new Erro("loja-sem-transportadoras", "Loja sem transportadoras ativas"), excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(ConfiguracaoDePluginInvalidaException.class)
    ProblemDetail configuracaoInvalida(ConfiguracaoDePluginInvalidaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, new Erro("configuracao-invalida", "Configuração inválida"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(PluginNaoInstaladoException.class)
    ProblemDetail pluginNaoInstalado(PluginNaoInstaladoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.NOT_FOUND, new Erro("plugin-nao-instalado", "Plugin não instalado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.NOT_FOUND, new Erro("recurso-nao-encontrado", "Recurso não encontrado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(CotacaoExpiradaException.class)
    ProblemDetail cotacaoExpirada(CotacaoExpiradaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.GONE, new Erro("cotacao-expirada", "Cotação expirada"), excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(CotacaoJaUtilizadaException.class)
    ProblemDetail cotacaoJaUtilizada(CotacaoJaUtilizadaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, new Erro("cotacao-ja-utilizada", "Cotação já utilizada"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(EnvioJaCanceladoException.class)
    ProblemDetail envioJaCancelado(EnvioJaCanceladoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, new Erro("envio-ja-cancelado", "Envio já cancelado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(LojaJaCadastradaException.class)
    ProblemDetail lojaJaCadastrada(LojaJaCadastradaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, new Erro("loja-ja-cadastrada", "Loja já cadastrada"),
                excecao.getMessage(), requisicao);
    }

    /** No other option to fall back on: the store must know the carrier did not answer (section 16). */
    @ExceptionHandler(TransportadoraIndisponivelException.class)
    ProblemDetail transportadoraIndisponivel(TransportadoraIndisponivelException excecao, HttpServletRequest requisicao) {
        LOG.warn("Transportadora indisponível em {}: {}", requisicao.getRequestURI(), excecao.getMessage());
        return problema(HttpStatus.BAD_GATEWAY, new Erro("transportadora-indisponivel", "Transportadora indisponível"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                "O parâmetro %s tem um valor inválido.".formatted(excecao.getName()), requisicao);
    }

    /** Never echoes internals: the details stay in the server log (section 17). */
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
