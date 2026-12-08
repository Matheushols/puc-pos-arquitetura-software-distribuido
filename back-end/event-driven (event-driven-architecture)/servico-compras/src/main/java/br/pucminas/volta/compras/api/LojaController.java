package br.pucminas.volta.compras.api;

import br.pucminas.volta.compras.aplicacao.CadastroDeLojas;
import br.pucminas.volta.compras.dominio.LojaParceira;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** RF02, for the administrator. */
@RestController
@RequestMapping("/api/v1/lojas")
public class LojaController {

    private final CadastroDeLojas cadastro;

    public LojaController(CadastroDeLojas cadastro) {
        this.cadastro = cadastro;
    }

    public record NovaLoja(@NotBlank @Size(max = 120) String nome,
                           @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("100") @Digits(integer = 3, fraction = 2)
                           BigDecimal percentual,
                           @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 2)
                           BigDecimal teto) {
    }

    public record Loja(UUID id, String nome, BigDecimal percentual, BigDecimal teto, boolean ativa) {

        static Loja de(LojaParceira loja) {
            return new Loja(loja.id(), loja.nome(), loja.percentual(), loja.teto(), loja.ativa());
        }
    }

    /** The only time the secret is shown: the store needs it to sign its webhooks. */
    public record LojaCadastrada(UUID id, String nome, BigDecimal percentual, BigDecimal teto, String segredoWebhook) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LojaCadastrada cadastrar(@Valid @RequestBody NovaLoja nova) {
        CadastroDeLojas.LojaCriada criada = cadastro.cadastrar(nova.nome(), nova.percentual(), nova.teto());
        LojaParceira loja = criada.loja();
        return new LojaCadastrada(loja.id(), loja.nome(), loja.percentual(), loja.teto(), criada.segredoWebhook());
    }

    @GetMapping
    public List<Loja> listar() {
        return cadastro.listar().stream().map(Loja::de).toList();
    }
}
