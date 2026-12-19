package br.pucminas.martelo.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.pucminas.martelo.aplicacao.GestaoDeHabilitacoes;
import br.pucminas.martelo.aplicacao.HabilitacaoDoComprador;
import br.pucminas.martelo.dominio.Habilitacao;
import br.pucminas.martelo.dominio.StatusHabilitacao;
import br.pucminas.martelo.seguranca.UsuarioDoToken;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** RF01 and RF02. */
@RestController
@RequestMapping("/api/leiloes/{codigo}/habilitacoes")
class HabilitacaoController {

    private final GestaoDeHabilitacoes gestao;

    HabilitacaoController(GestaoDeHabilitacoes gestao) {
        this.gestao = gestao;
    }

    record Pedido(@NotNull @Pattern(regexp = "\\d{11}|\\d{14}", message = "CPF ou CNPJ, só números") String documento,
                  @NotNull @Pattern(regexp = "[\\p{L} .'-]{2,76}/[A-Z]{2}", message = "cidade/UF") String cidadeUf) {
    }

    record Limite(@NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal limiteCredito) {
    }

    record Situacao(UUID compradorId, StatusHabilitacao status, BigDecimal limiteCredito, BigDecimal comprometido,
                    BigDecimal disponivel) {

        static Situacao de(Habilitacao habilitacao) {
            return new Situacao(habilitacao.compradorId(), habilitacao.status(), habilitacao.limiteCredito(),
                    habilitacao.comprometido(), habilitacao.disponivel());
        }
    }

    record ItemDaLista(String nome, String cidadeUf, Situacao habilitacao) {

        static ItemDaLista de(HabilitacaoDoComprador item) {
            return new ItemDaLista(item.nome(), item.cidadeUf(), Situacao.de(item.habilitacao()));
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Situacao solicitar(@PathVariable String codigo, @Valid @RequestBody Pedido pedido,
                       @AuthenticationPrincipal Jwt jwt) {
        return Situacao.de(gestao.solicitar(codigo, UsuarioDoToken.id(jwt), UsuarioDoToken.nome(jwt),
                pedido.documento(), pedido.cidadeUf()));
    }

    @GetMapping("/minha")
    Situacao minha(@PathVariable String codigo, @AuthenticationPrincipal Jwt jwt) {
        return Situacao.de(gestao.doUsuario(codigo, UsuarioDoToken.id(jwt)));
    }

    @GetMapping
    List<ItemDaLista> listar(@PathVariable String codigo) {
        return gestao.doLeilao(codigo).stream().map(ItemDaLista::de).toList();
    }

    @PutMapping("/{compradorId}/aprovacao")
    Situacao aprovar(@PathVariable String codigo, @PathVariable UUID compradorId, @Valid @RequestBody Limite limite,
                     @AuthenticationPrincipal Jwt jwt) {
        return Situacao.de(gestao.aprovar(codigo, compradorId, limite.limiteCredito(), UsuarioDoToken.login(jwt)));
    }

    @PutMapping("/{compradorId}/recusa")
    Situacao recusar(@PathVariable String codigo, @PathVariable UUID compradorId, @AuthenticationPrincipal Jwt jwt) {
        return Situacao.de(gestao.recusar(codigo, compradorId, UsuarioDoToken.login(jwt)));
    }

    @PutMapping("/{compradorId}/suspensao")
    Situacao suspender(@PathVariable String codigo, @PathVariable UUID compradorId, @AuthenticationPrincipal Jwt jwt) {
        return Situacao.de(gestao.suspender(codigo, compradorId, UsuarioDoToken.login(jwt)));
    }
}
