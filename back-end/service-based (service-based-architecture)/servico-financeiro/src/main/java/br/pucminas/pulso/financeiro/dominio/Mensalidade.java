package br.pucminas.pulso.financeiro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;

/** A monthly fee of an enrollment (section 13.2). */
@Entity
@Table(schema = "financeiro", name = "mensalidade")
public class Mensalidade {

    private static final Set<StatusMensalidade> EM_ABERTO = EnumSet.of(StatusMensalidade.ABERTA,
            StatusMensalidade.ATRASADA);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "matricula_id", nullable = false)
    private Long matriculaId;

    @Column(name = "aluno_id", nullable = false)
    private Long alunoId;

    @Column(nullable = false)
    private int numero;

    @Column(nullable = false)
    private LocalDate vencimento;

    @Column(name = "inicio_atraso", nullable = false)
    private LocalDate inicioAtraso;

    @Column(nullable = false)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusMensalidade status;

    @Version
    private long versao;

    protected Mensalidade() {
    }

    public static Mensalidade aberta(Long matriculaId, Long alunoId, int numero, LocalDate vencimento, BigDecimal valor) {
        Mensalidade mensalidade = new Mensalidade();
        mensalidade.matriculaId = matriculaId;
        mensalidade.alunoId = alunoId;
        mensalidade.numero = numero;
        mensalidade.valor = valor;
        mensalidade.status = StatusMensalidade.ABERTA;
        mensalidade.definirVencimento(vencimento);
        return mensalidade;
    }

    /** Days late on the given day, counted from the first business day on or after the due date (RN17). */
    public long diasDeAtraso(LocalDate dia) {
        return Math.max(0, ChronoUnit.DAYS.between(inicioAtraso, dia));
    }

    public boolean emAberto() {
        return EM_ABERTO.contains(status);
    }

    public boolean vencidaEm(LocalDate dia) {
        return emAberto() && diasDeAtraso(dia) > 0;
    }

    /** ABERTA becomes ATRASADA once the grace day of RN17 has passed. */
    public void atualizarAtraso(LocalDate hoje) {
        if (status == StatusMensalidade.ABERTA && diasDeAtraso(hoje) > 0) {
            status = StatusMensalidade.ATRASADA;
        }
    }

    public void pagar() {
        if (!emAberto()) {
            throw new IllegalStateException("A mensalidade %d está %s.".formatted(id, status));
        }
        status = StatusMensalidade.PAGA;
    }

    public void cancelar() {
        if (status != StatusMensalidade.ABERTA) {
            throw new IllegalStateException("Só uma mensalidade aberta pode ser cancelada.");
        }
        status = StatusMensalidade.CANCELADA;
    }

    /** Freezes push due dates (RN04): open fees follow the enrollment's calendar. */
    public void reprogramar(LocalDate novoVencimento) {
        if (status == StatusMensalidade.ABERTA) {
            definirVencimento(novoVencimento);
        }
    }

    private void definirVencimento(LocalDate novoVencimento) {
        this.vencimento = novoVencimento;
        this.inicioAtraso = CalendarioUtil.inicioAtraso(novoVencimento);
    }

    public Long getId() {
        return id;
    }

    public Long getMatriculaId() {
        return matriculaId;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public int getNumero() {
        return numero;
    }

    public LocalDate getVencimento() {
        return vencimento;
    }

    public LocalDate getInicioAtraso() {
        return inicioAtraso;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public StatusMensalidade getStatus() {
        return status;
    }
}
