package br.pucminas.aval.solicitacoes.api;

import br.pucminas.aval.fluxo.SituacaoConcessao;
import br.pucminas.aval.solicitacoes.aplicacao.NovoPedido;
import br.pucminas.aval.solicitacoes.aplicacao.Solicitacoes;
import br.pucminas.aval.solicitacoes.dominio.Pedido;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Section 14. The customer is identified by the header the app sends (real login is out of scope, section 3.2).
 * The actions answer 202: they only deliver a signal; the app reads the outcome with GET.
 */
@RestController
@RequestMapping("/api/v1/solicitacoes")
@Tag(name = "Solicitações")
public class SolicitacoesController {

    static final String CPF_DO_CLIENTE = "X-Cliente-Cpf";

    private final Solicitacoes solicitacoes;

    public SolicitacoesController(Solicitacoes solicitacoes) {
        this.solicitacoes = solicitacoes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Solicita um empréstimo e inicia o processo de concessão (RF02)")
    public PedidoAceito solicitar(@RequestHeader(CPF_DO_CLIENTE) String cpf, @Valid @RequestBody Solicitacao corpo) {
        Pedido pedido = solicitacoes.solicitar(corpo.paraNovoPedido(), cpf);
        return new PedidoAceito(pedido.id(), pedido.situacaoResumo().name(), "/api/v1/solicitacoes/" + pedido.id());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Situação do pedido etapa por etapa e a oferta, quando houver (RF03)")
    public SituacaoConcessao situacao(@RequestHeader(CPF_DO_CLIENTE) String cpf, @PathVariable UUID id) {
        return solicitacoes.situacao(id, cpf);
    }

    @PostMapping("/{id}/aceite")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Aceita ou recusa a oferta (RF06)")
    public void aceite(@RequestHeader(CPF_DO_CLIENTE) String cpf, @PathVariable UUID id,
                       @Valid @RequestBody Aceite corpo) {
        solicitacoes.responderOferta(id, corpo.aceita(), cpf);
    }

    @PostMapping("/{id}/chave-pix")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Informa outra chave PIX depois de um depósito recusado (RF08)")
    public void chavePix(@RequestHeader(CPF_DO_CLIENTE) String cpf, @PathVariable UUID id,
                         @Valid @RequestBody NovaChave corpo) {
        solicitacoes.informarNovaChave(id, corpo.chave(), cpf);
    }

    @PostMapping("/{id}/cancelamento")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Cancela o pedido antes da assinatura (RF09)")
    public void cancelamento(@RequestHeader(CPF_DO_CLIENTE) String cpf, @PathVariable UUID id,
                             @RequestBody(required = false) Cancelamento corpo) {
        solicitacoes.cancelar(id, corpo == null ? null : corpo.motivo(), cpf);
    }

    /** RN01 limits on the form; the age is checked by the service. */
    public record Solicitacao(
            @Schema(example = "12345670240") @NotBlank String cpf,
            @Schema(example = "Lucas Andrade") @NotBlank @Size(max = 200) String nome,
            @Schema(example = "1992-03-10") @NotNull @Past LocalDate nascimento,
            @Schema(example = "lucas@exemplo.com") @NotBlank @Email String email,
            @Schema(example = "31999990000") @NotBlank @Size(max = 30) String telefone,
            @Schema(example = "10000") @NotNull @DecimalMin("1000.00") @DecimalMax("50000.00") BigDecimal valor,
            @Schema(example = "12") @Min(6) @Max(24) int prazoMeses,
            @Schema(example = "4200") @NotNull @DecimalMin("1500.00") BigDecimal renda,
            @Schema(example = "lucas@ok") @NotBlank @Size(max = 77) String chavePix) {

        NovoPedido paraNovoPedido() {
            return new NovoPedido(cpf, nome, nascimento, email, telefone, valor, prazoMeses, renda, chavePix);
        }
    }

    public record PedidoAceito(UUID pedidoId, String situacao, String acompanhar) {
    }

    public record Aceite(@NotNull Boolean aceita) {
    }

    public record NovaChave(@NotBlank @Size(max = 77) String chave) {
    }

    public record Cancelamento(@Size(max = 500) String motivo) {
    }
}
