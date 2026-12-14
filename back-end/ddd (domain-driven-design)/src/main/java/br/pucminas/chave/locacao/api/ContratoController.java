package br.pucminas.chave.locacao.api;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.locacao.aplicacao.ConsultaDeContratos;
import br.pucminas.chave.locacao.aplicacao.Rescisoes;
import br.pucminas.chave.locacao.dominio.contrato.MotivoRescisao;
import br.pucminas.chave.plataforma.seguranca.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/contratos/{id}")
class ContratoController {

    private final ConsultaDeContratos consulta;
    private final Rescisoes rescisoes;
    private final UsuarioAtual usuario;

    ContratoController(ConsultaDeContratos consulta, Rescisoes rescisoes, UsuarioAtual usuario) {
        this.consulta = consulta;
        this.rescisoes = rescisoes;
        this.usuario = usuario;
    }

    record SolicitarRescisao(@NotNull LocalDate devolucao, MotivoRescisao motivo) {
    }

    /** Section 18.8: the whole computation, so the tenant can check it. */
    record SimulacaoResposta(LocalDate devolucao, String motivo, long mesesDoContrato, long mesesRestantes,
                             Dinheiro aluguelVigente, int multaPactuadaEmAlugueis, Dinheiro multaPactuada,
                             Dinheiro multa) {

        static SimulacaoResposta de(Rescisoes.Simulacao s) {
            var c = s.contrato();
            return new SimulacaoResposta(s.devolucao(), s.motivo().name(), c.vigencia().meses(),
                    c.vigencia().mesesRestantesApos(s.devolucao()), c.aluguelVigente(), c.multa().alugueis(),
                    c.aluguelVigente().vezes(c.multa().alugueis()), s.multa());
        }
    }

    record RescisaoResposta(LocalDate devolucao, String motivo, Dinheiro multa) {
    }

    @GetMapping
    ContratoResposta consultar(@PathVariable UUID id) {
        return ContratoResposta.de(consulta.consultar(new ContratoId(id), usuario.pessoaId()));
    }

    @GetMapping("/simulacao-rescisao")
    SimulacaoResposta simular(@PathVariable UUID id, @RequestParam LocalDate devolucao,
                              @RequestParam(defaultValue = "OUTRO") MotivoRescisao motivo) {
        return SimulacaoResposta.de(rescisoes.simular(new ContratoId(id), usuario.pessoaId(), devolucao, motivo));
    }

    @PostMapping("/rescisao")
    RescisaoResposta solicitar(@PathVariable UUID id, @Valid @RequestBody SolicitarRescisao pedido) {
        MotivoRescisao motivo = pedido.motivo() == null ? MotivoRescisao.OUTRO : pedido.motivo();
        var solicitada = rescisoes.solicitar(new ContratoId(id), usuario.pessoaId(), pedido.devolucao(), motivo);
        return new RescisaoResposta(solicitada.devolucao(), solicitada.motivo(), solicitada.multa());
    }
}
