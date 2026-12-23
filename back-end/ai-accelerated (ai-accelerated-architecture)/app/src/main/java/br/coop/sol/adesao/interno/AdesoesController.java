package br.coop.sol.adesao.interno;

import br.coop.sol.adesao.Adesoes;
import br.coop.sol.adesao.Assinante;
import br.coop.sol.adesao.Cpf;
import br.coop.sol.adesao.NovaAdesao;
import br.coop.sol.adesao.StatusAssinante;
import br.coop.sol.adesao.Unidade;
import br.coop.sol.plataforma.erros.RegraViolada;
import br.coop.sol.plataforma.seguranca.UsuarioDoSol;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Tag(name = "Adesão")
@RestController
@RequestMapping("/api/adesoes")
class AdesoesController {

    private static final int BYTES_DA_SENHA = 18;

    private final Adesoes adesoes;
    private final PasswordEncoder codificador;
    private final SecureRandom aleatorio = new SecureRandom();

    AdesoesController(Adesoes adesoes, PasswordEncoder codificador) {
        this.adesoes = adesoes;
        this.codificador = codificador;
    }

    record PedidoDeAdesao(@NotBlank @Size(max = 120) String nome,
                          @NotBlank String cpf,
                          @NotEmpty @Size(max = 10) List<@Valid @NotNull UnidadeInformada> unidades) {
    }

    record UnidadeInformada(@NotNull @Pattern(regexp = "[A-Za-z0-9-]{4,30}") String numeroUc,
                            @NotBlank @Size(max = 60) String distribuidora,
                            @NotNull @Size(min = 12, max = 12, message = "informe os últimos 12 meses")
                            List<@NotNull @PositiveOrZero @Digits(integer = 7, fraction = 2) BigDecimal> consumoKwh) {
    }

    /** The password is shown only here. The login is the number of any unit. */
    record AdesaoRecebida(UUID id, StatusAssinante status, String senha) {
    }

    record Aprovacao(@NotNull UUID usinaId) {
    }

    @Operation(summary = "Pede a adesão à cooperativa (UC01). Público")
    @SecurityRequirements
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AdesaoRecebida solicitar(@Valid @RequestBody PedidoDeAdesao pedido) {
        String senha = novaSenha();
        UUID id = adesoes.solicitar(new NovaAdesao(pedido.nome(), cpf(pedido), pedido.unidades().stream()
                .map(u -> Unidade.comHistorico(u.numeroUc(), u.distribuidora(), u.consumoKwh()))
                .toList()), codificador.encode(senha));
        return new AdesaoRecebida(id, StatusAssinante.SOLICITADO, senha);
    }

    @Operation(summary = "Consulta um assinante. O próprio assinante ou o operador")
    @GetMapping("/{id}")
    Assinante consultar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioDoSol usuario) {
        exigirAcesso(id, usuario);
        return adesoes.porId(id);
    }

    @Operation(summary = "Aprova e define a cota, ou coloca na lista de espera da usina (UC02)")
    @PostMapping("/{id}/aprovacao")
    Assinante aprovar(@PathVariable UUID id, @Valid @RequestBody Aprovacao aprovacao) {
        return adesoes.aprovar(id, aprovacao.usinaId());
    }

    @Operation(summary = "Pede a saída, com aviso de 90 dias (UC08)")
    @PostMapping("/{id}/saida")
    Assinante sair(@PathVariable UUID id, @AuthenticationPrincipal UsuarioDoSol usuario) {
        exigirAcesso(id, usuario);
        return adesoes.solicitarSaida(id);
    }

    private static void exigirAcesso(UUID id, UsuarioDoSol usuario) {
        if (!usuario.podeVerAssinante(id)) {
            throw RegraViolada.proibida("Estes dados são de outro assinante.");
        }
    }

    private static Cpf cpf(PedidoDeAdesao pedido) {
        try {
            return new Cpf(pedido.cpf());
        } catch (IllegalArgumentException invalido) {
            throw RegraViolada.invalida("cpf-invalido", "O CPF informado não é válido.");
        }
    }

    private String novaSenha() {
        byte[] bytes = new byte[BYTES_DA_SENHA];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
