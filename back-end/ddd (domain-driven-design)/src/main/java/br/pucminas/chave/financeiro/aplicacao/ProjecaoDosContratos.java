package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.financeiro.dominio.ContaCaucao;
import br.pucminas.chave.financeiro.dominio.ContasCaucao;
import br.pucminas.chave.financeiro.dominio.ContratoFinanceiro;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.linguagem.locacao.AluguelReajustado;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.linguagem.locacao.FimDoPrazoAlcancado;
import br.pucminas.chave.linguagem.locacao.RescisaoSolicitada;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

/**
 * Financeiro follows the lease through the published language of Locação, one aggregate per listener. Every
 * listener can run twice for the same event without changing the result.
 */
@Component
class ProjecaoDosContratos {

    private static final Logger log = LoggerFactory.getLogger(ProjecaoDosContratos.class);

    private final ContratosFinanceiros contratos;
    private final ContasCaucao contas;
    private final RegrasFinanceiras regras;

    ProjecaoDosContratos(ContratosFinanceiros contratos, ContasCaucao contas, RegrasFinanceiras regras) {
        this.contratos = contratos;
        this.contas = contas;
        this.regras = regras;
    }

    @ApplicationModuleListener
    void criarProjecao(ContratoAssinado evento) {
        if (contratos.porId(evento.contratoId()).isPresent()) return;
        contratos.salvar(ContratoFinanceiro.aPartirDe(evento, regras.taxaAdministracaoPct()));
        log.info("Financeiro: projeção do contrato {} criada", evento.contratoId());
    }

    @ApplicationModuleListener
    void abrirContaDaCaucao(ContratoAssinado evento) {
        if (contas.porId(evento.contratoId()).isPresent()) return;
        contas.salvar(ContaCaucao.abrir(evento.contratoId(), evento.caucao()));
        log.info("Financeiro: conta da caução do contrato {} aberta com {}", evento.contratoId(),
                evento.caucao().formatado());
    }

    @ApplicationModuleListener
    void aluguelReajustado(AluguelReajustado evento) {
        alterar(evento.contratoId(), contrato -> contrato.registrarReajuste(evento.data(), evento.novoValor()));
    }

    @ApplicationModuleListener
    void rescisaoSolicitada(RescisaoSolicitada evento) {
        alterar(evento.contratoId(), contrato -> contrato.registrarSaida(evento.devolucao(), evento.multa()));
    }

    @ApplicationModuleListener
    void fimDoPrazo(FimDoPrazoAlcancado evento) {
        alterar(evento.contratoId(), contrato -> contrato.registrarSaida(evento.devolucao(), Dinheiro.ZERO));
    }

    /** If the projection is not there yet, the exception keeps the event in the registry to be tried again. */
    private void alterar(ContratoId id, Consumer<ContratoFinanceiro> alteracao) {
        ContratoFinanceiro contrato = contratos.porId(id).orElseThrow(() -> new NaoEncontrado("Contrato", id));
        alteracao.accept(contrato);
        contratos.salvar(contrato);
    }
}
