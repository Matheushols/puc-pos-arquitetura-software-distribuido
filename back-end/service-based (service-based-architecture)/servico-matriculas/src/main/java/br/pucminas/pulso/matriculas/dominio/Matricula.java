package br.pucminas.pulso.matriculas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** An enrollment of a student in a plan, with the status transitions of section 13.1. */
@Entity
@Table(schema = "matriculas", name = "matricula")
public class Matricula {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aluno_id", nullable = false)
    private Long alunoId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "plano_id")
    private Plano plano;

    @Column(name = "unidade_base_id", nullable = false)
    private Long unidadeBaseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusMatricula status;

    @Column(nullable = false)
    private LocalDate inicio;

    @Column(name = "dia_vencimento", nullable = false)
    private int diaVencimento;

    @Column(name = "fim_fidelidade")
    private LocalDate fimFidelidade;

    /** Days of the freezes already started. They push the due dates and the end of the loyalty period. */
    @Column(name = "dias_congelados", nullable = false)
    private int diasCongelados;

    @Column(name = "encerrada_em")
    private LocalDate encerradaEm;

    @Column(name = "multa_cancelamento")
    private BigDecimal multaCancelamento;

    @Version
    private long versao;

    protected Matricula() {
    }

    /** A new enrollment waits for Financeiro to create the first charge before it opens the turnstile (section 10). */
    public static Matricula nova(Long alunoId, Plano plano, Long unidadeBaseId, LocalDate inicio) {
        Matricula matricula = new Matricula();
        matricula.alunoId = alunoId;
        matricula.plano = plano;
        matricula.unidadeBaseId = unidadeBaseId;
        matricula.status = StatusMatricula.AGUARDANDO_COBRANCA;
        matricula.inicio = inicio;
        matricula.diaVencimento = CalendarioDeVencimentos.diaDeVencimento(inicio);
        matricula.fimFidelidade = plano.temFidelidade() ? inicio.plusMonths(plano.getMesesFidelidade()) : null;
        return matricula;
    }

    public void ativar() {
        exigirStatus(StatusMatricula.AGUARDANDO_COBRANCA);
        status = StatusMatricula.ATIVA;
    }

    /** RN04: a started freeze suspends access and pushes due dates and the loyalty end by its days. */
    public void iniciarCongelamento(int dias) {
        exigirStatus(StatusMatricula.ATIVA);
        status = StatusMatricula.CONGELADA;
        empurrarDatas(dias);
    }

    public void terminarCongelamento() {
        exigirStatus(StatusMatricula.CONGELADA);
        status = StatusMatricula.ATIVA;
    }

    /** Early unfreeze: the days not used stop pushing the dates. */
    public void descongelarAntes(int diasNaoUsados) {
        terminarCongelamento();
        empurrarDatas(-diasNaoUsados);
    }

    public void cancelar(LocalDate hoje, BigDecimal multa) {
        exigirStatus(StatusMatricula.ATIVA);
        status = StatusMatricula.CANCELADA;
        encerradaEm = hoje;
        multaCancelamento = multa;
    }

    /** Plan change: the current enrollment ends and the front desk creates another one (RN02). */
    public void encerrar(LocalDate hoje) {
        exigirStatus(StatusMatricula.ATIVA);
        status = StatusMatricula.ENCERRADA;
        encerradaEm = hoje;
    }

    public LocalDate vencimentoDaMensalidade(int numero, List<Periodo> congelamentos) {
        return CalendarioDeVencimentos.vencimento(inicio, diaVencimento, numero, congelamentos);
    }

    public boolean dentroDaFidelidade(LocalDate dia) {
        return fimFidelidade != null && dia.isBefore(fimFidelidade);
    }

    private void empurrarDatas(int dias) {
        diasCongelados += dias;
        if (fimFidelidade != null) {
            fimFidelidade = fimFidelidade.plusDays(dias);
        }
    }

    private void exigirStatus(StatusMatricula esperado) {
        if (status != esperado) {
            throw new TransicaoInvalidaException(status, esperado);
        }
    }

    public Long getId() {
        return id;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public Plano getPlano() {
        return plano;
    }

    public Long getUnidadeBaseId() {
        return unidadeBaseId;
    }

    public StatusMatricula getStatus() {
        return status;
    }

    public LocalDate getInicio() {
        return inicio;
    }

    public int getDiaVencimento() {
        return diaVencimento;
    }

    public LocalDate getFimFidelidade() {
        return fimFidelidade;
    }

    public int getDiasCongelados() {
        return diasCongelados;
    }

    public LocalDate getEncerradaEm() {
        return encerradaEm;
    }

    public BigDecimal getMultaCancelamento() {
        return multaCancelamento;
    }
}
