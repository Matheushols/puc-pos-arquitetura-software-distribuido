package br.pucminas.balcao.pedidos.api;

import br.pucminas.balcao.pedidos.aplicacao.Pedidos;
import br.pucminas.balcao.pedidos.aplicacao.RepositorioDePedidos;
import br.pucminas.balcao.pedidos.aplicacao.RepositorioDePedidos.Aviso;
import br.pucminas.balcao.pedidos.dominio.ClasseDispensacao;
import br.pucminas.balcao.pedidos.dominio.ItemPedido;
import br.pucminas.balcao.pedidos.dominio.Pedido;
import br.pucminas.balcao.pedidos.dominio.StatusPedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** Only the BFF calls it: the gateway has no route here, and the prices come from the Catálogo through the BFF. */
@RestController
@RequestMapping("/pedidos")
class PedidosController {

    private final Pedidos pedidos;
    private final RepositorioDePedidos repositorio;

    PedidosController(Pedidos pedidos, RepositorioDePedidos repositorio) {
        this.pedidos = pedidos;
        this.repositorio = repositorio;
    }

    record NovoPedido(@Positive int lojaId, @NotBlank @Size(max = 80) String cartao, @Size(max = 80) String autorizado,
                      boolean descontoPendente, @NotNull @Size(min = 1, max = 30) List<@Valid NovoItem> itens) {
    }

    record NovoItem(@NotBlank String sku, @NotBlank String nome, @Min(1) @Max(20) int quantidade,
                    @NotNull @Positive BigDecimal precoUnitario,
                    @NotNull @DecimalMin("0") @DecimalMax("90") BigDecimal percentualDesconto,
                    @NotNull ClasseDispensacao classe) {

        ItemPedido paraDominio() {
            return ItemPedido.comPercentual(sku, nome, quantidade, precoUnitario, percentualDesconto, classe);
        }
    }

    record PedidoDoApp(UUID id, String codigoRetirada, StatusPedido status, int lojaId, BigDecimal total,
                       BigDecimal valorFinal, boolean descontoPendente, Instant criadoEm, Instant prazoPronto,
                       List<ItemPedido> itens, List<Aviso> avisos) {

        static PedidoDoApp de(Pedido p, List<Aviso> avisos) {
            return new PedidoDoApp(p.id(), p.codigoRetirada(), p.status(), p.lojaId(), p.total(), p.valorFinal(),
                    p.descontoPendente(), p.criadoEm(), p.prazoPronto(), p.itens(), avisos);
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    PedidoDoApp criar(@Valid @RequestBody NovoPedido novo, @AuthenticationPrincipal Jwt token,
                      @RequestHeader(value = "Idempotency-Key", required = false) String chave) {
        if (token.getClaimAsString("cpf_ref") == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Só clientes fazem pedidos.");
        }
        if (!novo.itens().stream().map(NovoItem::sku).allMatch(new HashSet<>()::add)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Produto repetido no pedido.");
        }
        if (chave != null && chave.length() > 80) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key longa demais.");
        }
        Pedidos.Cliente cliente = new Pedidos.Cliente(cliente(token), token.getClaimAsString("nome"),
                token.getClaimAsString("cpf_ref"), novo.cartao(), novo.autorizado());
        Pedido pedido = pedidos.criar(cliente, novo.lojaId(), novo.itens().stream().map(NovoItem::paraDominio).toList(),
                novo.descontoPendente(), chave);
        return PedidoDoApp.de(pedido, List.of());
    }

    @GetMapping
    List<PedidoDoApp> meus(@AuthenticationPrincipal Jwt token) {
        return repositorio.doCliente(cliente(token)).stream().map(p -> PedidoDoApp.de(p, List.of())).toList();
    }

    @GetMapping("/{id}")
    PedidoDoApp um(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        Pedido pedido = repositorio.buscar(id).filter(p -> p.e(cliente(token)) || daLoja(p, token))
                .orElseThrow(PedidosController::naoEncontrado);
        return PedidoDoApp.de(pedido, repositorio.avisos(id));
    }

    @PostMapping("/{id}/cancelamento")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void cancelar(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        repositorio.buscar(id).filter(p -> p.e(cliente(token))).orElseThrow(PedidosController::naoEncontrado);
        if (!pedidos.pedirCancelamento(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O pedido não pode ser cancelado agora.");
        }
    }

    private static UUID cliente(Jwt token) {
        return UUID.fromString(token.getSubject());
    }

    private static boolean daLoja(Pedido pedido, Jwt token) {
        Number loja = token.getClaim("loja_id");
        return loja != null && loja.intValue() == pedido.lojaId();
    }

    /** The same answer for a wrong id and for someone else's order (API1, section 20). */
    private static ResponseStatusException naoEncontrado() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado.");
    }
}
