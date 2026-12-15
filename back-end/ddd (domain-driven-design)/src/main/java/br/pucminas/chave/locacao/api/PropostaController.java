package br.pucminas.chave.locacao.api;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.locacao.aplicacao.AnaliseDoInquilino;
import br.pucminas.chave.locacao.aplicacao.Contratacao;
import br.pucminas.chave.locacao.aplicacao.Negociacao;
import br.pucminas.chave.locacao.dominio.analise.AnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.Renda;
import br.pucminas.chave.locacao.dominio.analise.TitularDaRenda;
import br.pucminas.chave.locacao.dominio.contrato.IndiceReajuste;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import br.pucminas.chave.plataforma.seguranca.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Section 17, context Locação: negotiation, tenant analysis and the lease. */
@RestController
class PropostaController {

    private final Negociacao negociacao;
    private final AnaliseDoInquilino analise;
    private final Contratacao contratacao;
    private final UsuarioAtual usuario;

    PropostaController(Negociacao negociacao, AnaliseDoInquilino analise, Contratacao contratacao,
                       UsuarioAtual usuario) {
        this.negociacao = negociacao;
        this.analise = analise;
        this.contratacao = contratacao;
        this.usuario = usuario;
    }

    record FazerProposta(@NotNull @Positive BigDecimal valor, @NotNull LocalDate entradaDesejada) {
    }

    record Contraproposta(@NotNull @Positive BigDecimal valor) {
    }

    record RendaInformada(@NotNull TitularDaRenda titular, @NotNull String cpf, @NotNull @Positive BigDecimal valor) {
    }

    record EnviarAnalise(@NotEmpty List<@Valid RendaInformada> rendas) {
    }

    record GerarContrato(@NotNull @Valid GarantiaInformada garantia, LocalDate inicio,
                         @Min(12) @Max(60) Integer meses, IndiceReajuste indice,
                         @Min(1) @Max(28) Integer diaVencimento) {
    }

    record RodadaResposta(int numero, String autor, Dinheiro valor, Instant em, Instant validaAte) {
    }

    record PropostaResposta(PropostaId id, AnuncioId anuncioId, String interessado, String proprietario,
                            LocalDate entradaDesejada, String status, List<RodadaResposta> rodadas) {

        static PropostaResposta de(Proposta p) {
            return new PropostaResposta(p.id(), p.anuncioId(), p.interessado().toString(), p.proprietario().toString(),
                    p.entradaDesejada(), p.status().name(), p.rodadas().stream()
                    .map(r -> new RodadaResposta(r.numero(), r.autor().name(), r.valor(), r.em(), r.validaAte()))
                    .toList());
        }
    }

    record AnaliseResposta(PropostaId propostaId, Dinheiro aluguel, Dinheiro rendaTotal, String resultado,
                           Instant decididaEm) {

        static AnaliseResposta de(AnaliseInquilino a) {
            return new AnaliseResposta(a.propostaId(), a.aluguel(), a.rendaTotal(), "APROVADA", a.decididaEm());
        }
    }

    @PostMapping("/api/v1/anuncios/{anuncioId}/propostas")
    @ResponseStatus(HttpStatus.CREATED)
    PropostaResposta fazer(@PathVariable UUID anuncioId, @Valid @RequestBody FazerProposta pedido) {
        return PropostaResposta.de(negociacao.fazerProposta(new AnuncioId(anuncioId), usuario.pessoaId(),
                Dinheiro.de(pedido.valor()), pedido.entradaDesejada()));
    }

    @GetMapping("/api/v1/propostas/{id}")
    PropostaResposta consultar(@PathVariable UUID id) {
        return PropostaResposta.de(negociacao.consultar(new PropostaId(id), usuario.pessoaId(),
                usuario.temPapel("ANALISTA")));
    }

    @PostMapping("/api/v1/propostas/{id}/contrapropostas")
    PropostaResposta contrapropor(@PathVariable UUID id, @Valid @RequestBody Contraproposta pedido) {
        return PropostaResposta.de(negociacao.contrapropor(new PropostaId(id), usuario.pessoaId(),
                Dinheiro.de(pedido.valor())));
    }

    @PostMapping("/api/v1/propostas/{id}/aceite")
    PropostaResposta aceitar(@PathVariable UUID id) {
        return PropostaResposta.de(negociacao.aceitar(new PropostaId(id), usuario.pessoaId()));
    }

    @PostMapping("/api/v1/propostas/{id}/recusa")
    PropostaResposta recusar(@PathVariable UUID id) {
        return PropostaResposta.de(negociacao.recusar(new PropostaId(id), usuario.pessoaId()));
    }

    /** Section 20: income is personal data, seen and sent only by the analyst. */
    @PostMapping("/api/v1/propostas/{id}/analise")
    @PreAuthorize("hasRole('ANALISTA')")
    @ResponseStatus(HttpStatus.CREATED)
    AnaliseResposta analisar(@PathVariable UUID id, @Valid @RequestBody EnviarAnalise pedido) {
        List<Renda> rendas = pedido.rendas().stream()
                .map(r -> new Renda(r.titular(), new Cpf(r.cpf()), Dinheiro.de(r.valor()))).toList();
        return AnaliseResposta.de(analise.analisar(new PropostaId(id), usuario.pessoaId(), rendas));
    }

    @GetMapping("/api/v1/propostas/{id}/analise")
    @PreAuthorize("hasRole('ANALISTA')")
    AnaliseResposta consultarAnalise(@PathVariable UUID id) {
        return AnaliseResposta.de(analise.consultar(new PropostaId(id)));
    }

    @PostMapping("/api/v1/propostas/{id}/contrato")
    @ResponseStatus(HttpStatus.CREATED)
    ContratoResposta gerarContrato(@PathVariable UUID id, @Valid @RequestBody GerarContrato pedido) {
        var proposta = negociacao.consultar(new PropostaId(id), usuario.pessoaId(), false);
        var contrato = contratacao.gerarContrato(proposta.id(), usuario.pessoaId(), pedido.garantia().paraDominio(),
                pedido.inicio() == null ? proposta.entradaDesejada() : pedido.inicio(),
                pedido.meses() == null ? 30 : pedido.meses(),
                pedido.indice() == null ? IndiceReajuste.IPCA : pedido.indice(),
                pedido.diaVencimento() == null ? 10 : pedido.diaVencimento());
        return ContratoResposta.de(contrato);
    }
}
