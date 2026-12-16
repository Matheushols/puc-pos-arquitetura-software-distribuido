package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.api.dto.AssinaturaDTO;
import br.pucminas.hospeda.api.dto.NovaAssinaturaDTO;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.webhooks.AssinaturasWebhook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** RF07: where the partner wants to receive reserva.criada, reserva.alterada and reserva.cancelada. */
@RestController
@RequestMapping("/v1/webhooks")
@Tag(name = "Webhooks")
class WebhooksController {

    private final AssinaturasWebhook assinaturas;

    WebhooksController(AssinaturasWebhook assinaturas) {
        this.assinaturas = assinaturas;
    }

    @PostMapping
    @Operation(summary = "Cadastra uma URL de webhook; o segredo da assinatura só vem nesta resposta")
    ResponseEntity<AssinaturaDTO> cadastrar(Parceiro parceiro, @Valid @RequestBody NovaAssinaturaDTO pedido) {
        AssinaturasWebhook.NovaAssinatura nova = assinaturas.cadastrar(parceiro.id(), pedido.url(),
                pedido.eventos());
        return ResponseEntity.created(URI.create("/v1/webhooks/" + nova.assinatura().id()))
                .body(AssinaturaDTO.de(nova.assinatura(), nova.segredo()));
    }

    @GetMapping
    @Operation(summary = "Lista as URLs de webhook do parceiro")
    List<AssinaturaDTO> listar(Parceiro parceiro) {
        return assinaturas.doParceiro(parceiro.id()).stream().map(a -> AssinaturaDTO.de(a, null)).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta uma URL de webhook")
    AssinaturaDTO consultar(Parceiro parceiro, @PathVariable UUID id) {
        return AssinaturaDTO.de(assinaturas.buscar(parceiro.id(), id), null);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove uma URL de webhook")
    ResponseEntity<Void> remover(Parceiro parceiro, @PathVariable UUID id) {
        assinaturas.remover(parceiro.id(), id);
        return ResponseEntity.noContent().build();
    }
}
