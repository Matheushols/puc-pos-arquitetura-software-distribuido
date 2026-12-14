package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Section 11.4: the local projection of a lease in Financeiro. It keeps only what billing needs, fed by
 * ContratoAssinado, AluguelReajustado and RescisaoSolicitada; the Contrato aggregate of Locação is never imported.
 */
@AggregateRoot
public class ContratoFinanceiro {

    @Identity
    private final ContratoId contratoId;
    private final PessoaId proprietario;
    private final PessoaId inquilino;
    private final LocalDate inicio;
    private final LocalDate fim;
    private final int diaVencimento;
    private final BigDecimal multaPct;
    private final BigDecimal jurosMesPct;
    private final BigDecimal taxaAdministracaoPct;
    private final List<AluguelVigente> alugueis;
    private LocalDate devolucao;
    private Dinheiro multaRescisoria;
    private StatusContratoFinanceiro status;
    private final long versao;

    private ContratoFinanceiro(ContratoId contratoId, PessoaId proprietario, PessoaId inquilino, LocalDate inicio,
                               LocalDate fim, int diaVencimento, BigDecimal multaPct, BigDecimal jurosMesPct,
                               BigDecimal taxaAdministracaoPct, List<AluguelVigente> alugueis, LocalDate devolucao,
                               Dinheiro multaRescisoria, StatusContratoFinanceiro status, long versao) {
        this.contratoId = contratoId;
        this.proprietario = proprietario;
        this.inquilino = inquilino;
        this.inicio = inicio;
        this.fim = fim;
        this.diaVencimento = diaVencimento;
        this.multaPct = multaPct;
        this.jurosMesPct = jurosMesPct;
        this.taxaAdministracaoPct = taxaAdministracaoPct;
        this.alugueis = new ArrayList<>(alugueis);
        this.alugueis.sort(Comparator.comparing(AluguelVigente::desde));
        this.devolucao = devolucao;
        this.multaRescisoria = multaRescisoria;
        this.status = status;
        this.versao = versao;
    }

    public static ContratoFinanceiro aPartirDe(ContratoAssinado assinado, BigDecimal taxaAdministracaoPct) {
        return new ContratoFinanceiro(assinado.contratoId(), assinado.proprietario(), assinado.inquilino(),
                assinado.inicio(), assinado.fim(), assinado.diaVencimento(), assinado.multaAtrasoPct(),
                assinado.jurosMesPct(), taxaAdministracaoPct,
                List.of(new AluguelVigente(assinado.inicio(), assinado.aluguel())), null, null,
                StatusContratoFinanceiro.ATIVO, 0);
    }

    public static ContratoFinanceiro reconstituir(ContratoId contratoId, PessoaId proprietario, PessoaId inquilino,
                                                  LocalDate inicio, LocalDate fim, int diaVencimento,
                                                  BigDecimal multaPct, BigDecimal jurosMesPct,
                                                  BigDecimal taxaAdministracaoPct, List<AluguelVigente> alugueis,
                                                  LocalDate devolucao, Dinheiro multaRescisoria,
                                                  StatusContratoFinanceiro status, long versao) {
        return new ContratoFinanceiro(contratoId, proprietario, inquilino, inicio, fim, diaVencimento, multaPct,
                jurosMesPct, taxaAdministracaoPct, alugueis, devolucao, multaRescisoria, status, versao);
    }

    /** Reacting to AluguelReajustado. The same review twice changes nothing. */
    public void registrarReajuste(LocalDate data, Dinheiro novoValor) {
        if (alugueis.stream().anyMatch(a -> a.desde().equals(data))) return;
        alugueis.add(new AluguelVigente(data, novoValor));
        alugueis.sort(Comparator.comparing(AluguelVigente::desde));
    }

    /** Reacting to RescisaoSolicitada or FimDoPrazoAlcancado. */
    public void registrarSaida(LocalDate dataDevolucao, Dinheiro multa) {
        if (status == StatusContratoFinanceiro.ACERTADO) return;
        this.devolucao = dataDevolucao;
        this.multaRescisoria = multa;
        this.status = StatusContratoFinanceiro.EM_SAIDA;
    }

    public void marcarAcertado() {
        status = StatusContratoFinanceiro.ACERTADO;
    }

    /** The rent in force on a day. */
    public Dinheiro aluguelEm(LocalDate dia) {
        Dinheiro valor = alugueis.getFirst().valor();
        for (AluguelVigente aluguel : alugueis) {
            if (!aluguel.desde().isAfter(dia)) valor = aluguel.valor();
        }
        return valor;
    }

    /** The last day the tenant uses the home: the day before the move-out, or the last day of the lease. */
    public LocalDate ultimoDiaDeUso() {
        return devolucao != null ? devolucao.minusDays(1) : fim;
    }

    /** Every competência of the lease, from the first month to the month of the last day of use. */
    public List<Competencia> competencias() {
        List<Competencia> todas = new ArrayList<>();
        for (Competencia c = Competencia.de(inicio); !c.primeiroDia().isAfter(ultimoDiaDeUso()); c = c.seguinte()) {
            todas.add(c);
        }
        return todas;
    }

    /**
     * RN-F01 and RN-F02: a full month is charged in full; the first and the last month only for the days used,
     * {@code rent x days used / days of the month}. A review counts from the month after it (section 18.6).
     */
    public Dinheiro valorDa(Competencia competencia) {
        LocalDate primeiroDiaDeUso = competencia.primeiroDia().isBefore(inicio) ? inicio : competencia.primeiroDia();
        LocalDate ultimoDia = competencia.ultimoDia().isAfter(ultimoDiaDeUso()) ? ultimoDiaDeUso()
                : competencia.ultimoDia();
        long diasUsados = ultimoDia.toEpochDay() - primeiroDiaDeUso.toEpochDay() + 1;
        Dinheiro aluguel = aluguelEm(primeiroDiaDeUso);
        return diasUsados == competencia.dias() ? aluguel : aluguel.proporcional(diasUsados, competencia.dias());
    }

    /** RN-L09: the rent of a month is due on the due day of the following month. */
    public LocalDate vencimentoDa(Competencia competencia) {
        return competencia.seguinte().mes().atDay(diaVencimento);
    }

    public boolean ehParte(PessoaId pessoa) {
        return proprietario.equals(pessoa) || inquilino.equals(pessoa);
    }

    public void exigirParte(PessoaId pessoa) {
        if (!ehParte(pessoa)) throw new AcessoNegado("Só as partes veem as finanças do contrato");
    }

    public ContratoId contratoId() {
        return contratoId;
    }

    public PessoaId proprietario() {
        return proprietario;
    }

    public PessoaId inquilino() {
        return inquilino;
    }

    public LocalDate inicio() {
        return inicio;
    }

    public LocalDate fim() {
        return fim;
    }

    public int diaVencimento() {
        return diaVencimento;
    }

    public BigDecimal multaPct() {
        return multaPct;
    }

    public BigDecimal jurosMesPct() {
        return jurosMesPct;
    }

    public BigDecimal taxaAdministracaoPct() {
        return taxaAdministracaoPct;
    }

    public List<AluguelVigente> alugueis() {
        return List.copyOf(alugueis);
    }

    public LocalDate devolucao() {
        return devolucao;
    }

    public Dinheiro multaRescisoria() {
        return multaRescisoria;
    }

    public StatusContratoFinanceiro status() {
        return status;
    }

    public long versao() {
        return versao;
    }
}
