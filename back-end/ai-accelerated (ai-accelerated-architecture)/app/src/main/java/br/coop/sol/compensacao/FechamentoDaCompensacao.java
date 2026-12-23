package br.coop.sol.compensacao;

import br.coop.sol.compensacao.interno.GatewayDePagamento;
import br.coop.sol.compensacao.interno.RepositorioDeCobrancas;
import br.coop.sol.compensacao.interno.RepositorioDeCompensacao;
import br.coop.sol.compensacao.interno.RepositorioDeDemonstrativos;
import br.coop.sol.compensacao.regras.RelatorioDeCompensacao;
import br.coop.sol.plataforma.cifra.Resumo;
import br.coop.sol.plataforma.erros.RegraViolada;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** UC05 to UC07, as in section 14.5: import, calculate, and only after an approval charge (RN08). */
@Service
public class FechamentoDaCompensacao {

    private final RepositorioDeCompensacao compensacoes;
    private final RepositorioDeDemonstrativos demonstrativos;
    private final RepositorioDeCobrancas cobrancas;
    private final GatewayDePagamento gateway;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    FechamentoDaCompensacao(RepositorioDeCompensacao compensacoes, RepositorioDeDemonstrativos demonstrativos,
                            RepositorioDeCobrancas cobrancas, GatewayDePagamento gateway,
                            ApplicationEventPublisher eventos, Clock relogio) {
        this.compensacoes = compensacoes;
        this.demonstrativos = demonstrativos;
        this.cobrancas = cobrancas;
        this.gateway = gateway;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** All or nothing. Until the approval, a corrected file replaces the previous one. */
    @Transactional
    public ResumoDoFechamento importar(String conteudo) {
        RelatorioDeCompensacao relatorio = RelatorioDeCompensacao.ler(conteudo);
        String distribuidora = relatorio.distribuidora();
        YearMonth mes = relatorio.mes();
        compensacoes.travar(distribuidora, mes);
        exigirNaoAprovado(distribuidora, mes);

        List<UUID> usinas = compensacoes.usinasComParticipantes(distribuidora, mes);
        if (usinas.isEmpty()) {
            throw RegraViolada.invalida("rateio-inexistente",
                    "Nenhuma lista de rateio vale em " + mes + " na distribuidora " + distribuidora + ".");
        }
        compensacoes.substituir(relatorio, usinas);
        conferir(relatorio, usinas);
        usinas.forEach(usina -> demonstrativos.calcular(usina, mes));
        compensacoes.registrarImportacao(distribuidora, mes, Resumo.sha256(conteudo), relogio.instant());

        ResumoDoFechamento resumo = resumo(distribuidora, mes);
        eventos.publishEvent(new RelatorioDeCompensacaoImportado(distribuidora, mes, relatorio.linhas().size()));
        eventos.publishEvent(new EconomiaCalculada(distribuidora, mes, resumo.demonstrativos(), resumo.pendentes()));
        return resumo;
    }

    @Transactional
    public ResumoDoFechamento aprovar(String distribuidora, YearMonth mes) {
        compensacoes.travar(distribuidora, mes);
        resumo(distribuidora, mes);
        exigirNaoAprovado(distribuidora, mes);
        List<GatewayDePagamento.Pedido> pedidos = demonstrativos.aCobrar(distribuidora, mes);
        cobrancas.incluir(mes, pedidos, gateway.emitir(mes, pedidos));
        compensacoes.registrarAprovacao(distribuidora, mes, relogio.instant());
        BigDecimal total = pedidos.stream().map(GatewayDePagamento.Pedido::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        eventos.publishEvent(new CobrancaEmitida(distribuidora, mes, pedidos.size(), total));
        return resumo(distribuidora, mes);
    }

    public ResumoDoFechamento resumo(String distribuidora, YearMonth mes) {
        return demonstrativos.resumo(distribuidora, mes).orElseThrow(() -> RegraViolada.naoEncontrada(
                "O relatório de " + mes + " da " + distribuidora + " ainda não foi importado."));
    }

    public Demonstrativo demonstrativo(String numeroUc, YearMonth mes) {
        return demonstrativos.buscar(numeroUc, mes).orElseThrow(() -> RegraViolada.naoEncontrada(
                "Não há demonstrativo de " + mes + " para a unidade " + numeroUc + "."));
    }

    /** The gateway may repeat a notice: only the first one is an event. */
    @Transactional
    public void registrarPagamento(String idExterno) {
        if (!cobrancas.existe(idExterno)) {
            throw RegraViolada.naoEncontrada("Cobrança " + idExterno + " não encontrada.");
        }
        cobrancas.pagar(idExterno, relogio.instant()).ifPresent(eventos::publishEvent);
    }

    private void exigirNaoAprovado(String distribuidora, YearMonth mes) {
        if (compensacoes.aprovado(distribuidora, mes)) {
            throw RegraViolada.conflito("fechamento-aprovado",
                    "O fechamento de " + mes + " da " + distribuidora + " já foi aprovado e cobrado.");
        }
    }

    private void conferir(RelatorioDeCompensacao relatorio, List<UUID> usinas) {
        YearMonth mes = relatorio.mes();
        if (compensacoes.geracaoEmAberto(usinas, mes)) {
            throw RegraViolada.conflito("geracao-em-aberto",
                    "Feche a geração de " + mes + " de todas as usinas antes de importar o relatório.");
        }
        recusar("unidades-desconhecidas", "Unidades fora da lista de rateio",
                compensacoes.unidadesDesconhecidas(relatorio, usinas));
        recusar("credito-acima-do-gerado", "Unidades com mais crédito do que a usina gerou para elas",
                compensacoes.unidadesComCreditoDemais(usinas, mes));
        if (!compensacoes.temTarifaETransicao(usinas, mes)) {
            throw RegraViolada.conflito("vigencia-ausente", "Falta cadastrar a tarifa, o percentual do Fio B ou o "
                    + "desconto que vale em " + mes + ".");
        }
    }

    private static void recusar(String tipo, String mensagem, List<String> unidades) {
        if (!unidades.isEmpty()) {
            throw RegraViolada.invalida(tipo, mensagem + ": " + String.join(", ", unidades) + ".");
        }
    }
}
