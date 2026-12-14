package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.financeiro.dominio.eventos.CobrancaGerada;
import br.pucminas.chave.financeiro.dominio.eventos.PagamentoRegistrado;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Section 10.5: what is owed for one competência. It carries the contractual late charges, so it computes the
 * amount due on any day by itself.
 */
@AggregateRoot
public class Cobranca {

    private static final BigDecimal DIAS_DO_MES_COMERCIAL = BigDecimal.valueOf(30);
    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    @Identity
    private final CobrancaId id;
    private final ContratoId contratoId;
    private final Competencia competencia;
    private final TipoCobranca tipo;
    private final String descricao;
    private final Dinheiro valor;
    private final LocalDate vencimento;
    private final BigDecimal multaPct;
    private final BigDecimal jurosMesPct;
    private StatusCobranca status;
    private LocalDate quitadaEm;
    private Dinheiro valorPago;
    private EncargosAtraso encargos;
    private final long versao;

    private Cobranca(CobrancaId id, ContratoId contratoId, Competencia competencia, TipoCobranca tipo,
                     String descricao, Dinheiro valor, LocalDate vencimento, BigDecimal multaPct,
                     BigDecimal jurosMesPct, StatusCobranca status, LocalDate quitadaEm, Dinheiro valorPago,
                     EncargosAtraso encargos, long versao) {
        this.id = id;
        this.contratoId = contratoId;
        this.competencia = competencia;
        this.tipo = tipo;
        this.descricao = descricao;
        this.valor = valor;
        this.vencimento = vencimento;
        this.multaPct = multaPct;
        this.jurosMesPct = jurosMesPct;
        this.status = status;
        this.quitadaEm = quitadaEm;
        this.valorPago = valorPago;
        this.encargos = encargos;
        this.versao = versao;
    }

    /** The rent of one competência, with the value and the due date the lease defines. */
    public static Cobranca doAluguel(ContratoFinanceiro contrato, Competencia competencia) {
        return new Cobranca(CobrancaId.novo(), contrato.contratoId(), competencia, TipoCobranca.ALUGUEL,
                "Aluguel de " + competencia, contrato.valorDa(competencia), contrato.vencimentoDa(competencia),
                contrato.multaPct(), contrato.jurosMesPct(), StatusCobranca.ABERTA, null, null, null, 0);
    }

    /** A one-off charge: the settlement difference or a repair upheld later. */
    public static Cobranca avulsa(ContratoFinanceiro contrato, TipoCobranca tipo, String descricao, Dinheiro valor,
                                  LocalDate vencimento) {
        return new Cobranca(CobrancaId.novo(), contrato.contratoId(), Competencia.de(vencimento), tipo, descricao,
                valor, vencimento, contrato.multaPct(), contrato.jurosMesPct(), StatusCobranca.ABERTA, null, null,
                null, 0);
    }

    public static Cobranca reconstituir(CobrancaId id, ContratoId contratoId, Competencia competencia,
                                        TipoCobranca tipo, String descricao, Dinheiro valor, LocalDate vencimento,
                                        BigDecimal multaPct, BigDecimal jurosMesPct, StatusCobranca status,
                                        LocalDate quitadaEm, Dinheiro valorPago, EncargosAtraso encargos,
                                        long versao) {
        return new Cobranca(id, contratoId, competencia, tipo, descricao, valor, vencimento, multaPct, jurosMesPct,
                status, quitadaEm, valorPago, encargos, versao);
    }

    public CobrancaGerada geracao() {
        return new CobrancaGerada(id, contratoId, descricao, valor, vencimento);
    }

    /** RN-F03: 10% penalty and 1% a month of interest, pro rata by day, on a payment after the due date. */
    public EncargosAtraso encargosEm(LocalDate data) {
        long diasDeAtraso = ChronoUnit.DAYS.between(vencimento, data);
        if (diasDeAtraso <= 0) return EncargosAtraso.NENHUM;
        Dinheiro multa = valor.percentual(multaPct);
        Dinheiro juros = valor.fracao(jurosMesPct.multiply(BigDecimal.valueOf(diasDeAtraso)),
                CEM.multiply(DIAS_DO_MES_COMERCIAL));
        return new EncargosAtraso(multa, juros);
    }

    public Dinheiro totalDevidoEm(LocalDate data) {
        return valor.mais(encargosEm(data).total());
    }

    public PagamentoRegistrado registrarPagamento(LocalDate data, Dinheiro pago) {
        exigirEmAberto();
        Dinheiro devido = totalDevidoEm(data);
        if (!pago.equals(devido)) throw new ValorPagoDiferenteDoDevido(pago, devido);
        encargos = encargosEm(data);
        status = encargos.existem() ? StatusCobranca.PAGA_COM_ENCARGOS : StatusCobranca.PAGA;
        quitadaEm = data;
        valorPago = pago;
        return new PagamentoRegistrado(id, contratoId, pago, data);
    }

    /** RN-F05: deducted from the deposit. Returns what was deducted. */
    public Dinheiro compensar(LocalDate data) {
        exigirEmAberto();
        encargos = encargosEm(data);
        valorPago = totalDevidoEm(data);
        quitadaEm = data;
        status = StatusCobranca.COMPENSADA;
        return valorPago;
    }

    /** Returns whether it became overdue now. */
    public boolean marcarVencidaSePassou(LocalDate hoje) {
        if (status != StatusCobranca.ABERTA || !hoje.isAfter(vencimento)) return false;
        status = StatusCobranca.VENCIDA;
        return true;
    }

    public boolean emAberto() {
        return status.emAberto();
    }

    private void exigirEmAberto() {
        if (!emAberto()) throw new CobrancaJaPaga(id);
    }

    public CobrancaId id() {
        return id;
    }

    public ContratoId contratoId() {
        return contratoId;
    }

    public Competencia competencia() {
        return competencia;
    }

    public TipoCobranca tipo() {
        return tipo;
    }

    public String descricao() {
        return descricao;
    }

    public Dinheiro valor() {
        return valor;
    }

    public LocalDate vencimento() {
        return vencimento;
    }

    public BigDecimal multaPct() {
        return multaPct;
    }

    public BigDecimal jurosMesPct() {
        return jurosMesPct;
    }

    public StatusCobranca status() {
        return status;
    }

    public LocalDate quitadaEm() {
        return quitadaEm;
    }

    public Dinheiro valorPago() {
        return valorPago;
    }

    public EncargosAtraso encargos() {
        return encargos;
    }

    public long versao() {
        return versao;
    }
}
