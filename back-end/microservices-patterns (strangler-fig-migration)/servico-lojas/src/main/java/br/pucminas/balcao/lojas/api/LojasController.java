package br.pucminas.balcao.lojas.api;

import br.pucminas.balcao.lojas.cadastro.Loja;
import br.pucminas.balcao.lojas.cadastro.Lojas;
import br.pucminas.balcao.lojas.retirada.Balcao;
import br.pucminas.balcao.lojas.separacao.FilaDeSeparacao;
import br.pucminas.balcao.lojas.separacao.Separacao;
import br.pucminas.balcao.lojas.separacao.Separacoes;
import br.pucminas.balcao.lojas.separacao.StatusSeparacao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The tablet of the store. Every operation is limited to the store of the token. */
@RestController
@RequestMapping("/api/lojas")
class LojasController {

    private final Lojas lojas;
    private final Separacoes separacoes;
    private final FilaDeSeparacao fila;
    private final Balcao balcao;

    LojasController(Lojas lojas, Separacoes separacoes, FilaDeSeparacao fila, Balcao balcao) {
        this.lojas = lojas;
        this.separacoes = separacoes;
        this.fila = fila;
        this.balcao = balcao;
    }

    /** What the tablet shows. The pickup code is not here: it has to come from the customer. */
    record NaFila(UUID pedidoId, StatusSeparacao status, String clienteNome, boolean prioritaria, Instant prazo,
                  Instant prontaEm, boolean descontoPendente, boolean pagoNaRetirada, List<Separacao.Item> itens) {

        static NaFila de(Separacao s) {
            return new NaFila(s.pedidoId(), s.status(), s.clienteNome(), s.prioritaria(), s.prazo(), s.prontaEm(),
                    s.descontoPendente(), s.pagoNaRetirada(), s.itens());
        }
    }

    record Retirada(@NotBlank String codigo, @NotBlank String nomeNoDocumento, Set<String> receitasConferidas,
                    String comprovantePdv, boolean aceitaValorCheio) {
    }

    @GetMapping
    List<Loja> todas() {
        return lojas.todas();
    }

    @GetMapping("/{loja}/separacoes")
    List<NaFila> fila(@PathVariable int loja, @RequestParam(defaultValue = "A_SEPARAR") StatusSeparacao status,
                      @AuthenticationPrincipal Jwt token) {
        atendente(loja, token);
        return separacoes.daLoja(loja, status).stream().map(NaFila::de).toList();
    }

    @PostMapping("/{loja}/separacoes/{pedido}/pronta")
    NaFila pronta(@PathVariable int loja, @PathVariable UUID pedido, @AuthenticationPrincipal Jwt token) {
        atendente(loja, token);
        return NaFila.de(fila.pronta(loja, pedido));
    }

    @PostMapping("/{loja}/separacoes/{pedido}/itens/{sku}/falta")
    NaFila semProduto(@PathVariable int loja, @PathVariable UUID pedido, @PathVariable String sku,
                      @AuthenticationPrincipal Jwt token) {
        atendente(loja, token);
        return NaFila.de(fila.semProduto(loja, pedido, sku));
    }

    @GetMapping("/{loja}/separacoes/{pedido}/previa")
    Balcao.ValorNoBalcao previa(@PathVariable int loja, @PathVariable UUID pedido,
                                @RequestParam(defaultValue = "") Set<String> receitas, @AuthenticationPrincipal Jwt token) {
        return balcao.previa(pedido, receitas, atendente(loja, token));
    }

    @PostMapping("/{loja}/separacoes/{pedido}/retirada")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void retirar(@PathVariable int loja, @PathVariable UUID pedido, @Valid @RequestBody Retirada retirada,
                 @AuthenticationPrincipal Jwt token) {
        Set<String> receitas = retirada.receitasConferidas() == null ? Set.of() : retirada.receitasConferidas();
        balcao.retirar(pedido, new Balcao.Pedido(retirada.codigo(), retirada.nomeNoDocumento(), receitas,
                retirada.comprovantePdv(), retirada.aceitaValorCheio()), atendente(loja, token));
    }

    @PostMapping("/{loja}/separacoes/{pedido}/devolucao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void devolver(@PathVariable int loja, @PathVariable UUID pedido, @AuthenticationPrincipal Jwt token) {
        balcao.devolver(pedido, atendente(loja, token));
    }

    private static Balcao.Atendente atendente(int loja, Jwt token) {
        Number daLoja = token.getClaim("loja_id");
        if (daLoja == null || daLoja.intValue() != loja) {
            throw new AccessDeniedException("O usuário não é desta loja.");
        }
        return new Balcao.Atendente(loja, token.getClaimAsString("crf"), token.getTokenValue());
    }
}
