package br.pucminas.chave.anuncios.api;

import br.pucminas.chave.anuncios.aplicacao.GestaoDeAnuncios;
import br.pucminas.chave.anuncios.dominio.Anuncio;
import br.pucminas.chave.anuncios.dominio.Caracteristicas;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Endereco;
import br.pucminas.chave.plataforma.seguranca.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Section 17, context Anúncios. */
@RestController
@RequestMapping("/api/v1/anuncios")
class AnuncioController {

    private final GestaoDeAnuncios gestao;
    private final UsuarioAtual usuario;

    AnuncioController(GestaoDeAnuncios gestao, UsuarioAtual usuario) {
        this.gestao = gestao;
        this.usuario = usuario;
    }

    record PublicarAnuncio(@NotBlank String logradouro, @NotBlank String bairro, @NotBlank String cidade,
                           @Min(0) int quartos, @NotNull @Positive BigDecimal areaM2,
                           @NotNull @Positive BigDecimal valorPedido) {
    }

    record Republicar(@Positive BigDecimal valorPedido) {
    }

    record AnuncioResposta(AnuncioId id, String proprietario, Endereco endereco, int quartos, BigDecimal areaM2,
                           Dinheiro valorPedido, String status) {

        static AnuncioResposta de(Anuncio a) {
            return new AnuncioResposta(a.id(), a.proprietario().toString(), a.endereco(),
                    a.caracteristicas().quartos(), a.caracteristicas().areaM2(), a.valorPedido(), a.status().name());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AnuncioResposta publicar(@Valid @RequestBody PublicarAnuncio pedido) {
        Anuncio anuncio = gestao.publicar(usuario.pessoaId(),
                new Endereco(pedido.logradouro(), pedido.bairro(), pedido.cidade()),
                new Caracteristicas(pedido.quartos(), pedido.areaM2()), Dinheiro.de(pedido.valorPedido()));
        return AnuncioResposta.de(anuncio);
    }

    @GetMapping
    List<AnuncioResposta> buscar(@RequestParam(required = false) String cidade,
                                 @RequestParam(required = false) Integer quartos) {
        return gestao.buscar(cidade, quartos).stream().map(AnuncioResposta::de).toList();
    }

    @GetMapping("/{id}")
    AnuncioResposta consultar(@PathVariable UUID id) {
        return AnuncioResposta.de(gestao.consultar(new AnuncioId(id)));
    }

    @PostMapping("/{id}/republicacao")
    AnuncioResposta republicar(@PathVariable UUID id, @Valid @RequestBody(required = false) Republicar pedido) {
        Dinheiro valor = pedido == null || pedido.valorPedido() == null ? null : Dinheiro.de(pedido.valorPedido());
        return AnuncioResposta.de(gestao.republicar(new AnuncioId(id), usuario.pessoaId(), valor));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void retirar(@PathVariable UUID id) {
        gestao.retirar(new AnuncioId(id), usuario.pessoaId());
    }
}
