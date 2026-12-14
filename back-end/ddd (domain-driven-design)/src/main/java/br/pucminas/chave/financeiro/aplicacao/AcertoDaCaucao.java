package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.financeiro.dominio.AcertoCaucao;
import br.pucminas.chave.financeiro.dominio.CalculadoraAcertoCaucao;
import br.pucminas.chave.financeiro.dominio.Cobranca;
import br.pucminas.chave.financeiro.dominio.Cobrancas;
import br.pucminas.chave.financeiro.dominio.ContaCaucao;
import br.pucminas.chave.financeiro.dominio.ContasCaucao;
import br.pucminas.chave.financeiro.dominio.ContratoFinanceiro;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.financeiro.dominio.SaidaAindaNaoRegistrada;
import br.pucminas.chave.financeiro.dominio.TipoCobranca;
import br.pucminas.chave.linguagem.financeiro.CaucaoAcertada;
import br.pucminas.chave.linguagem.vistorias.ReparoMantidoAposContestacao;
import br.pucminas.chave.linguagem.vistorias.VistoriaDeSaidaConcluida;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * RF13 and section 18.9: the exit inspection closes the lease's money. The last proportional charge is created,
 * the open charges, the penalty and the repairs are deducted from the deposit, and the result is published.
 * <p>
 * A deliberate exception to "one aggregate per transaction": the deposit account and the charges it compensates
 * change together, so that no charge is ever both compensated and still open.
 */
@Component
class AcertoDaCaucao {

    private static final int DIAS_PARA_PAGAR_DIFERENCA = 10;

    private final ContratosFinanceiros contratos;
    private final ContasCaucao contas;
    private final Cobrancas cobrancas;
    private final Faturamento faturamento;
    private final CalculadoraAcertoCaucao calculadora;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    AcertoDaCaucao(ContratosFinanceiros contratos, ContasCaucao contas, Cobrancas cobrancas, Faturamento faturamento,
                   CalculadoraAcertoCaucao calculadora, ApplicationEventPublisher eventos, Clock relogio) {
        this.contratos = contratos;
        this.contas = contas;
        this.cobrancas = cobrancas;
        this.faturamento = faturamento;
        this.calculadora = calculadora;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @ApplicationModuleListener
    void vistoriaDeSaidaConcluida(VistoriaDeSaidaConcluida vistoria) {
        var id = vistoria.contratoId();
        ContratoFinanceiro contrato = contratos.porId(id).orElseThrow(() -> new NaoEncontrado("Contrato", id));
        if (contrato.devolucao() == null) throw new SaidaAindaNaoRegistrada();
        ContaCaucao conta = contas.porId(id).orElseThrow(() -> new NaoEncontrado("Conta da caução", id));
        if (conta.acertada()) return;

        LocalDate hoje = LocalDate.now(relogio);
        faturamento.gerarTodasAteASaida(id);
        List<Cobranca> emAberto = cobrancas.emAbertoDoContrato(id);
        AcertoCaucao acerto = conta.acertar(calculadora.debitos(contrato, emAberto, vistoria.reparos(), hoje), hoje);
        emAberto.forEach(cobranca -> {
            cobranca.compensar(hoje);
            cobrancas.salvar(cobranca);
        });
        if (acerto.aCobrar().ehPositivo()) {
            cobrancas.salvar(Cobranca.avulsa(contrato, TipoCobranca.DIFERENCA_ACERTO, "Diferença do acerto da caução",
                    acerto.aCobrar(), hoje.plusDays(DIAS_PARA_PAGAR_DIFERENCA)));
        }
        contas.salvar(conta);
        contrato.marcarAcertado();
        contratos.salvar(contrato);
        eventos.publishEvent(new CaucaoAcertada(id, acerto.totalDebitos(), acerto.aDevolver(), acerto.aCobrar(), hoje));
    }

    /** RN-V03: a repair disputed during the inspection and upheld after the settlement is charged on its own. */
    @ApplicationModuleListener
    void reparoMantido(ReparoMantidoAposContestacao evento) {
        var id = evento.contratoId();
        ContratoFinanceiro contrato = contratos.porId(id).orElseThrow(() -> new NaoEncontrado("Contrato", id));
        cobrancas.salvar(Cobranca.avulsa(contrato, TipoCobranca.REPARO, "Reparo: " + evento.descricao(),
                evento.orcamento(), LocalDate.now(relogio).plusDays(DIAS_PARA_PAGAR_DIFERENCA)));
    }
}
