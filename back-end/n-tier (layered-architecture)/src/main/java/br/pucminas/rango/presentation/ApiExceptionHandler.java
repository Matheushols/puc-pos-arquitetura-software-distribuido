package br.pucminas.rango.presentation;

import br.pucminas.rango.business.excecao.CupomInvalidoException;
import br.pucminas.rango.business.excecao.ForaDoRaioException;
import br.pucminas.rango.business.excecao.ItemIndisponivelException;
import br.pucminas.rango.business.excecao.PedidoMinimoException;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.excecao.RestauranteFechadoException;
import br.pucminas.rango.business.excecao.TransicaoInvalidaException;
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
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The only place that decides HTTP status codes. Business exceptions know nothing about HTTP:
 * 400 comes from the presentation layer, 404/409/422 from the business layer (section 14).
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final Erro REQUISICAO_INVALIDA = new Erro("requisicao-invalida", "Requisição inválida");
    private static final Erro REGRA_DE_NEGOCIO = new Erro("regra-de-negocio", "Regra de negócio violada");
    private static final Erro CONFLITO = new Erro("conflito-de-atualizacao", "Conflito de atualização, tente novamente");

    private static final Map<Class<? extends RegraNegocioException>, Erro> VIOLACOES = Map.of(
            RestauranteFechadoException.class, new Erro("restaurante-fechado", "Restaurante fechado"),
            ForaDoRaioException.class, new Erro("fora-do-raio-de-entrega", "Endereço fora do raio de entrega"),
            PedidoMinimoException.class, new Erro("pedido-minimo", "Pedido abaixo do mínimo"),
            ItemIndisponivelException.class, new Erro("item-indisponivel", "Item indisponível"),
            CupomInvalidoException.class, new Erro("cupom-invalido", "Cupom inválido"));

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.NOT_FOUND, new Erro("recurso-nao-encontrado", "Recurso não encontrado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(RecursoDuplicadoException.class)
    ProblemDetail duplicado(RecursoDuplicadoException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, new Erro("recurso-duplicado", "Recurso já cadastrado"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(TransicaoInvalidaException.class)
    ProblemDetail transicaoInvalida(TransicaoInvalidaException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, new Erro("transicao-invalida", "Transição de status inválida"),
                excecao.getMessage(), requisicao);
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    ProblemDetail conflito(Exception excecao, HttpServletRequest requisicao) {
        LOG.warn("Conflito de concorrência em {}: {}", requisicao.getRequestURI(), excecao.getClass().getSimpleName());
        return problema(HttpStatus.CONFLICT, CONFLITO,
                "Outra operação alterou este registro ao mesmo tempo. Tente de novo.", requisicao);
    }

    @ExceptionHandler(RegraNegocioException.class)
    ProblemDetail regraDeNegocio(RegraNegocioException excecao, HttpServletRequest requisicao) {
        Erro erro = VIOLACOES.getOrDefault(excecao.getClass(), REGRA_DE_NEGOCIO);
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, erro, excecao.getMessage(), requisicao);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException excecao, HttpServletRequest requisicao) {
        return problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                "O parâmetro %s tem um valor inválido.".formatted(excecao.getName()), requisicao);
    }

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
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, REQUISICAO_INVALIDA,
                campos, servlet(requisicao)));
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
