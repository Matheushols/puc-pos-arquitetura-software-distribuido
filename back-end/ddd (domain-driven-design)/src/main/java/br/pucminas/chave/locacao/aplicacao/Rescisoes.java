package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.linguagem.locacao.RescisaoSolicitada;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import br.pucminas.chave.locacao.dominio.contrato.MotivoRescisao;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** RF11: simulate and ask for the early termination. The penalty is always computed by the lease. */
@Service
public class Rescisoes {

    private final Contratos contratos;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    Rescisoes(Contratos contratos, ApplicationEventPublisher eventos, Clock relogio) {
        this.contratos = contratos;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    public record Simulacao(Contrato contrato, LocalDate devolucao, MotivoRescisao motivo, Dinheiro multa) {
    }

    @Transactional(readOnly = true)
    public Simulacao simular(ContratoId id, PessoaId solicitante, LocalDate devolucao, MotivoRescisao motivo) {
        Contrato contrato = carregar(id);
        contrato.exigirParte(solicitante);
        Dinheiro multa = contrato.calcularMultaRescisoria(devolucao, motivo, LocalDate.now(relogio));
        return new Simulacao(contrato, devolucao, motivo, multa);
    }

    @Transactional
    public RescisaoSolicitada solicitar(ContratoId id, PessoaId solicitante, LocalDate devolucao,
                                        MotivoRescisao motivo) {
        Contrato contrato = carregar(id);
        contrato.exigirInquilino(solicitante);
        RescisaoSolicitada solicitada = contrato.solicitarRescisao(devolucao, motivo, LocalDate.now(relogio),
                relogio.instant());
        contratos.salvar(contrato);
        eventos.publishEvent(solicitada);
        return solicitada;
    }

    private Contrato carregar(ContratoId id) {
        return contratos.porId(id).orElseThrow(() -> new NaoEncontrado("Contrato", id));
    }
}
