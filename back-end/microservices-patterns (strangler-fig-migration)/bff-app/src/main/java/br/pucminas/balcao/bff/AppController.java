package br.pucminas.balcao.bff;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.UUID;

/** The API of the app. The monolith answers the same paths for the customers still on the old side (section 8.2). */
@RestController
@RequestMapping("/api/app")
class AppController {

    private final Composicao composicao;
    private final Servicos servicos;

    AppController(Composicao composicao, Servicos servicos) {
        this.composicao = composicao;
        this.servicos = servicos;
    }

    record NovoPedido(@Min(1) int lojaId, @NotNull @Size(min = 1, max = 30) List<@Valid Item> itens,
                      @NotBlank @Size(max = 80) String cartao, @Size(max = 80) String autorizado) {

        record Item(@NotBlank String sku, @Min(1) @Max(20) int quantidade) {
        }

        Composicao.NovoPedido paraCompor() {
            return new Composicao.NovoPedido(lojaId, itens.stream()
                    .map(item -> new Composicao.NovoPedido.Item(item.sku(), item.quantidade())).toList(), cartao, autorizado);
        }
    }

    /** Which side answered: it makes the traffic split visible. */
    @ModelAttribute
    void caminho(HttpServletResponse resposta) {
        resposta.setHeader("X-Caminho", "novo");
    }

    @GetMapping("/produtos/{sku}")
    Composicao.TelaDoProduto produto(@PathVariable String sku, @RequestParam double lat, @RequestParam double lon,
                                     @AuthenticationPrincipal Jwt token) {
        return composicao.produto(sku, lat, lon, clienteRef(token));
    }

    @PostMapping("/pedidos")
    @ResponseStatus(HttpStatus.ACCEPTED)
    ObjectNode criar(@Valid @RequestBody NovoPedido novo, @AuthenticationPrincipal Jwt token,
                     @RequestHeader(value = "Idempotency-Key", required = false) String chave) {
        return composicao.criarPedido(novo.paraCompor(), clienteRef(token), token.getTokenValue(), chave);
    }

    @GetMapping("/pedidos")
    List<ObjectNode> pedidos(@AuthenticationPrincipal Jwt token) {
        return composicao.pedidos(token.getTokenValue());
    }

    @GetMapping("/pedidos/{id}")
    ObjectNode pedido(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        return composicao.pedido(id, token.getTokenValue());
    }

    @PostMapping("/pedidos/{id}/cancelamento")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void cancelar(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        servicos.cancelar(id, token.getTokenValue());
    }

    private static String clienteRef(Jwt token) {
        String referencia = token.getClaimAsString("cpf_ref");
        if (referencia == null) {
            throw new AccessDeniedException("Só clientes usam o app.");
        }
        return referencia;
    }

    /** A refusal of a service is already a Problem Details written for the customer: it goes through as it is. */
    @ExceptionHandler(HttpClientErrorException.class)
    ResponseEntity<byte[]> recusa(HttpClientErrorException erro) {
        MediaType tipo = erro.getResponseHeaders() == null ? null : erro.getResponseHeaders().getContentType();
        return ResponseEntity.status(erro.getStatusCode())
                .contentType(tipo == null ? MediaType.APPLICATION_PROBLEM_JSON : tipo)
                .body(erro.getResponseBodyAsByteArray());
    }

    @ExceptionHandler(RestClientException.class)
    ResponseEntity<ProblemDetail> semResposta(RestClientException erro) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).header(HttpHeaders.RETRY_AFTER, "5")
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                        "Não foi possível concluir agora. Tente de novo em alguns segundos."));
    }
}
