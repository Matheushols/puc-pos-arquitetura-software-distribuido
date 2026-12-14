package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.financeiro.dominio.eventos.PagamentoRegistrado;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.time.LocalDate;

/**
 * RN-F04: what the owner receives from one payment, minus the administration fee, 2 business days after it was
 * received. Penalty and interest are transferred too, with the same fee.
 */
@AggregateRoot
public class Repasse {

    @Identity
    private final RepasseId id;
    private final CobrancaId cobrancaId;
    private final ContratoId contratoId;
    private final PessoaId proprietario;
    private final Dinheiro bruto;
    private final Dinheiro taxa;
    private final Dinheiro liquido;
    private final LocalDate previsto;
    private StatusRepasse status;
    private final long versao;

    private Repasse(RepasseId id, CobrancaId cobrancaId, ContratoId contratoId, PessoaId proprietario, Dinheiro bruto,
                    Dinheiro taxa, Dinheiro liquido, LocalDate previsto, StatusRepasse status, long versao) {
        this.id = id;
        this.cobrancaId = cobrancaId;
        this.contratoId = contratoId;
        this.proprietario = proprietario;
        this.bruto = bruto;
        this.taxa = taxa;
        this.liquido = liquido;
        this.previsto = previsto;
        this.status = status;
        this.versao = versao;
    }

    public static Repasse doPagamento(PagamentoRegistrado pagamento, ContratoFinanceiro contrato,
                                      int diasUteisParaRepasse) {
        Dinheiro taxa = pagamento.valorPago().percentual(contrato.taxaAdministracaoPct());
        return new Repasse(RepasseId.novo(), pagamento.cobrancaId(), pagamento.contratoId(), contrato.proprietario(),
                pagamento.valorPago(), taxa, pagamento.valorPago().menos(taxa),
                DiasUteis.somar(pagamento.recebidoEm(), diasUteisParaRepasse), StatusRepasse.PREVISTO, 0);
    }

    public static Repasse reconstituir(RepasseId id, CobrancaId cobrancaId, ContratoId contratoId,
                                       PessoaId proprietario, Dinheiro bruto, Dinheiro taxa, Dinheiro liquido,
                                       LocalDate previsto, StatusRepasse status, long versao) {
        return new Repasse(id, cobrancaId, contratoId, proprietario, bruto, taxa, liquido, previsto, status, versao);
    }

    /** Returns whether it was made now. */
    public boolean realizarSeChegouODia(LocalDate hoje) {
        if (status != StatusRepasse.PREVISTO || hoje.isBefore(previsto)) return false;
        status = StatusRepasse.REALIZADO;
        return true;
    }

    public RepasseId id() {
        return id;
    }

    public CobrancaId cobrancaId() {
        return cobrancaId;
    }

    public ContratoId contratoId() {
        return contratoId;
    }

    public PessoaId proprietario() {
        return proprietario;
    }

    public Dinheiro bruto() {
        return bruto;
    }

    public Dinheiro taxa() {
        return taxa;
    }

    public Dinheiro liquido() {
        return liquido;
    }

    public LocalDate previsto() {
        return previsto;
    }

    public StatusRepasse status() {
        return status;
    }

    public long versao() {
        return versao;
    }
}
