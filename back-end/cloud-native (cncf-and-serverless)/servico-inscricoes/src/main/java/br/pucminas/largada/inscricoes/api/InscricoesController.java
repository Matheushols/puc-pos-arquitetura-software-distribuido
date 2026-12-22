package br.pucminas.largada.inscricoes.api;

import br.pucminas.largada.inscricoes.aplicacao.Inscricoes;
import br.pucminas.largada.inscricoes.dados.ListaDeEspera;
import br.pucminas.largada.inscricoes.dominio.Cpf;
import br.pucminas.largada.inscricoes.dominio.Inscricao;
import br.pucminas.largada.inscricoes.dominio.InscricaoRecusadaException;
import br.pucminas.largada.inscricoes.dominio.Meio;
import br.pucminas.largada.inscricoes.dominio.Mensagens;
import br.pucminas.largada.inscricoes.dominio.StatusEspera;
import br.pucminas.largada.inscricoes.dominio.StatusInscricao;
import br.pucminas.largada.plataforma.erros.Problema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The runner knows the id of the entry; it is random, so it works as the key to it. */
@Tag(name = "Inscrições", description = "Inscrição do corredor na abertura, lista de espera, cancelamento e consulta.")
@RestController
@RequestMapping("/api/inscricoes")
class InscricoesController {

    private final Inscricoes inscricoes;
    private final Mensagens mensagens;

    InscricoesController(Inscricoes inscricoes, @Value("${largada.defeito-apostrofo}") boolean defeito) {
        this.inscricoes = inscricoes;
        this.mensagens = new Mensagens(defeito);
    }

    record NovaInscricao(@NotNull UUID provaId, @NotBlank String cpf, @NotBlank @Size(max = 120) String nome,
                         @NotBlank String categoria, @NotNull Meio meio, Boolean nomePublico) {
    }

    record InscricaoDoCorredor(UUID id, StatusInscricao status, UUID provaId, String categoria, BigDecimal preco,
                               Meio meio, String qrCode, Instant reservadaAte, Integer numeroPeito, String chip,
                               String mensagem) {

        static InscricaoDoCorredor de(Inscricao i, String mensagem) {
            return new InscricaoDoCorredor(i.id(), i.status(), i.provaId(), i.categoria(), i.preco(), i.meio(),
                    i.qrCode(), i.reservadaAte(), i.numeroPeito(), i.chip(), mensagem);
        }
    }

    record LugarNaEspera(UUID esperaId, StatusEspera status, Long posicao, Instant ofertaAte, String mensagem) {
    }

    /** 201 with the charge, or 200 with the place in the waiting list: a sold-out race is not an error (section 19). */
    @PostMapping
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Vaga reservada (Pix) ou inscrição já confirmada (cartão)",
                    content = @Content(schema = @Schema(implementation = InscricaoDoCorredor.class))),
            @ApiResponse(responseCode = "200", description = "Vagas esgotadas: lugar na lista de espera",
                    content = @Content(schema = @Schema(implementation = LugarNaEspera.class)))})
    ResponseEntity<Object> inscrever(@Valid @RequestBody NovaInscricao nova) {
        if (!Cpf.valido(nova.cpf())) {
            throw new Problema(HttpStatus.BAD_REQUEST, "cpf-invalido", "CPF inválido.");
        }
        boolean publico = nova.nomePublico() == null || nova.nomePublico();
        Inscricoes.Inicio inicio = inscricoes.iniciar(new Inscricoes.Pedido(nova.provaId(), nova.cpf(), nova.nome().strip(),
                nova.categoria(), nova.meio(), publico));
        return switch (inicio) {
            case Inscricoes.Reservada r -> ResponseEntity.status(HttpStatus.CREATED)
                    .body(InscricaoDoCorredor.de(r.inscricao(), mensagemDe(r.inscricao(), nova.nome())));
            case Inscricoes.NaEspera e -> ResponseEntity.ok(new LugarNaEspera(e.esperaId(), StatusEspera.EM_ESPERA,
                    e.posicao(), null, mensagens.listaDeEspera(nova.nome(), e.posicao())));
        };
    }

    @GetMapping("/{id}")
    InscricaoDoCorredor uma(@PathVariable UUID id) {
        return InscricaoDoCorredor.de(inscricoes.buscar(id), null);
    }

    /** Tries the charge again after a failure of the gateway. */
    @PostMapping("/{id}/cobranca")
    InscricaoDoCorredor cobrar(@PathVariable UUID id) {
        return InscricaoDoCorredor.de(inscricoes.cobrarDeNovo(id), null);
    }

    @PostMapping("/{id}/cancelamento")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void cancelar(@PathVariable UUID id) {
        inscricoes.cancelar(id);
    }

    @GetMapping("/espera/{id}")
    LugarNaEspera lugar(@PathVariable UUID id) {
        ListaDeEspera.Lugar lugar = inscricoes.lugar(id);
        Long posicao = lugar.status() == StatusEspera.EM_ESPERA ? inscricoes.posicao(id) : null;
        return new LugarNaEspera(id, lugar.status(), posicao, lugar.ofertaAte(), null);
    }

    @PostMapping("/espera/{id}/aceite")
    @ResponseStatus(HttpStatus.CREATED)
    InscricaoDoCorredor aceitar(@PathVariable UUID id) {
        Inscricao inscricao = inscricoes.aceitarOferta(id);
        return InscricaoDoCorredor.de(inscricao, mensagemDe(inscricao, inscricoes.nome(inscricao.nomeCifrado())));
    }

    /** The text follows the status in the answer: the confirmation of a card may arrive before or after it. */
    private String mensagemDe(Inscricao inscricao, String nome) {
        if (inscricao.status() == StatusInscricao.CONFIRMADA) {
            return mensagens.inscricaoConfirmada(nome, inscricao.numeroPeito());
        }
        return inscricao.meio() == Meio.CARTAO ? mensagens.cartaoEmConfirmacao(nome) : mensagens.vagaReservada(nome);
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> recusada(InscricaoRecusadaException erro) {
        HttpStatus status = erro.tipo().equals("categoria-inexistente") ? HttpStatus.BAD_REQUEST : HttpStatus.CONFLICT;
        return new Problema(status, erro.tipo(), erro.getMessage()).resposta();
    }
}
