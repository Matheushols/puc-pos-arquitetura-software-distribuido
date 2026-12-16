package br.pucminas.bloco.entidades;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/** The charge (boleto) of one unit for one month: its quota plus the additional items (RN13). */
public final class Cobranca implements Entidade {

    private final CobrancaId id;
    private final UnidadeId unidade;
    private final Competencia competencia;
    private final Dinheiro principal;
    private final List<ItemAdicional> adicionais;
    private final LocalDate vencimento;
    private StatusCobranca status;
    private String nossoNumero;
    private String linhaDigitavel;
    private LocalDate pagoEm;
    private Dinheiro valorPago;
    private Encargos encargos;

    private Cobranca(CobrancaId id, UnidadeId unidade, Competencia competencia, Dinheiro principal,
                     List<ItemAdicional> adicionais, LocalDate vencimento) {
        this.id = Objects.requireNonNull(id, "id");
        this.unidade = Objects.requireNonNull(unidade, "unidade");
        this.competencia = Objects.requireNonNull(competencia, "competencia");
        this.principal = Objects.requireNonNull(principal, "principal");
        this.adicionais = List.copyOf(adicionais);
        this.vencimento = Objects.requireNonNull(vencimento, "vencimento");
        this.status = StatusCobranca.EMITIDA;
        this.encargos = Encargos.NENHUM;
    }

    public static Cobranca emitir(CobrancaId id, Cota cota, Competencia competencia, List<ItemAdicional> adicionais,
                                  LocalDate vencimento) {
        return new Cobranca(id, cota.unidade(), competencia, cota.valor(), adicionais, vencimento);
    }

    /** A stored charge, read back as it was. */
    public static Cobranca reconstituir(CobrancaId id, UnidadeId unidade, Competencia competencia, Dinheiro principal,
                                        List<ItemAdicional> adicionais, LocalDate vencimento, StatusCobranca status,
                                        String nossoNumero, String linhaDigitavel, LocalDate pagoEm,
                                        Dinheiro valorPago, Encargos encargos) {
        Cobranca cobranca = new Cobranca(id, unidade, competencia, principal, adicionais, vencimento);
        cobranca.status = status;
        cobranca.nossoNumero = nossoNumero;
        cobranca.linhaDigitavel = linhaDigitavel;
        cobranca.pagoEm = pagoEm;
        cobranca.valorPago = valorPago;
        cobranca.encargos = encargos;
        return cobranca;
    }

    /** The provider registered the boleto. */
    public void registrarBoleto(String nossoNumero, String linhaDigitavel) {
        this.nossoNumero = Objects.requireNonNull(nossoNumero, "nossoNumero");
        this.linhaDigitavel = Objects.requireNonNull(linhaDigitavel, "linhaDigitavel");
    }

    /** The quota plus the additional items. */
    public Dinheiro total() {
        return principal.mais(Dinheiro.somar(adicionais.stream().map(ItemAdicional::valor)));
    }

    /** RN07: nothing up to the due date; after it, penalty and interest on the total. */
    public Encargos encargosEm(LocalDate dia, PoliticaEncargos politica) {
        if (!dia.isAfter(vencimento)) return Encargos.NENHUM;
        return politica.calcular(total(), ChronoUnit.DAYS.between(vencimento, dia));
    }

    public Dinheiro devidoEm(LocalDate dia, PoliticaEncargos politica) {
        return total().mais(encargosEm(dia, politica).total());
    }

    public void registrarPagamento(LocalDate dia, Dinheiro valor, PoliticaEncargos politica) {
        if (estaPaga()) throw new CobrancaJaPaga(id);
        Encargos devidos = encargosEm(dia, politica);
        Dinheiro devido = total().mais(devidos.total());
        if (!devido.equals(valor)) throw new PagamentoDivergente(devido, valor);
        this.pagoEm = dia;
        this.valorPago = valor;
        this.encargos = devidos;
        this.status = devidos.existem() ? StatusCobranca.PAGA_COM_ENCARGOS : StatusCobranca.PAGA;
    }

    public boolean estaPaga() {
        return status == StatusCobranca.PAGA || status == StatusCobranca.PAGA_COM_ENCARGOS;
    }

    /** RN08: a charge past its due date and not paid. */
    public boolean vencidaEm(LocalDate dia) {
        return !estaPaga() && dia.isAfter(vencimento);
    }

    public StatusCobranca statusEm(LocalDate dia) {
        return vencidaEm(dia) ? StatusCobranca.VENCIDA : status;
    }

    public CobrancaId id() {
        return id;
    }

    public UnidadeId unidade() {
        return unidade;
    }

    public Competencia competencia() {
        return competencia;
    }

    public Dinheiro principal() {
        return principal;
    }

    public List<ItemAdicional> adicionais() {
        return adicionais;
    }

    public LocalDate vencimento() {
        return vencimento;
    }

    public StatusCobranca status() {
        return status;
    }

    public String nossoNumero() {
        return nossoNumero;
    }

    public String linhaDigitavel() {
        return linhaDigitavel;
    }

    public LocalDate pagoEm() {
        return pagoEm;
    }

    public Dinheiro valorPago() {
        return valorPago;
    }

    /** The charges actually paid; zero until the payment. */
    public Encargos encargos() {
        return encargos;
    }
}
