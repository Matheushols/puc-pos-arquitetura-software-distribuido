package br.pucminas.trilha.assinaturas.api;

import br.pucminas.trilha.assinaturas.aplicacao.Compras;
import br.pucminas.trilha.assinaturas.dominio.CompraAvulsa;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/compras")
@Tag(name = "Compras avulsas")
public class ComprasController {

    private final Compras compras;

    public ComprasController(Compras compras) {
        this.compras = compras;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Compra um curso avulso pelo preço do instrutor (RN04)")
    public CompraResposta comprar(@AuthenticationPrincipal Jwt token, @Valid @RequestBody PedidoDePagamento pedido) {
        if (pedido.cursoId() == null || pedido.cursoId().isBlank()) {
            throw new IllegalArgumentException("Informe o cursoId.");
        }
        return CompraResposta.de(compras.comprar(token.getSubject(), pedido.cursoId(), pedido.cartao()));
    }

    @GetMapping
    @Operation(summary = "Compras do aluno")
    public List<CompraResposta> minhas(@AuthenticationPrincipal Jwt token) {
        return compras.doAluno(token.getSubject()).stream().map(CompraResposta::de).toList();
    }

    @PostMapping("/{id}/reembolso")
    @Operation(summary = "Reembolso integral em até 7 dias da compra (RN05)")
    public CompraResposta reembolsar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return CompraResposta.de(compras.reembolsar(id, token.getSubject()));
    }

    public record CompraResposta(UUID id, String cursoId, BigDecimal valor, String status, Instant pagaEm) {
        static CompraResposta de(CompraAvulsa c) {
            return new CompraResposta(c.id(), c.cursoId(), c.valor(), c.status().name(), c.pagaEm());
        }
    }
}
