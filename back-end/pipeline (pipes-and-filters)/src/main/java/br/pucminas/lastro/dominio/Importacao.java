package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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

import java.time.Instant;
import java.time.LocalDate;

/** One statement sent for import, and the lifecycle of section 12.1. */
@Entity
@Table(name = "importacao")
public class Importacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id")
    private ContaBancaria conta;

    @Column(name = "nome_arquivo", nullable = false, length = 255)
    private String nomeArquivo;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private FormatoExtrato formato;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatusImportacao status = StatusImportacao.RECEBIDA;

    @Column(name = "filtro_que_falhou", length = 60)
    private String filtroQueFalhou;

    @Column(name = "periodo_de")
    private LocalDate periodoDe;

    @Column(name = "periodo_ate")
    private LocalDate periodoAte;

    @Column(name = "iniciada_em", nullable = false)
    private Instant iniciadaEm;

    @Column(name = "concluida_em")
    private Instant concluidaEm;

    @Embedded
    private ResumoImportacao resumo;

    protected Importacao() {
    }

    public Importacao(ContaBancaria conta, String nomeArquivo, String sha256, FormatoExtrato formato,
                      LocalDate periodoDe, LocalDate periodoAte, Instant iniciadaEm) {
        this.conta = conta;
        this.nomeArquivo = nomeArquivo;
        this.sha256 = sha256;
        this.formato = formato;
        this.periodoDe = periodoDe;
        this.periodoAte = periodoAte;
        this.iniciadaEm = iniciadaEm;
    }

    public void iniciarProcessamento() {
        exigirStatus(StatusImportacao.RECEBIDA);
        status = StatusImportacao.PROCESSANDO;
    }

    public void concluir(ResumoImportacao resumoFinal, Instant quando) {
        exigirStatus(StatusImportacao.PROCESSANDO);
        status = StatusImportacao.CONCLUIDA;
        resumo = resumoFinal;
        concluidaEm = quando;
    }

    public void falhar(String filtro, Instant quando) {
        status = StatusImportacao.FALHOU;
        filtroQueFalhou = filtro;
        concluidaEm = quando;
    }

    private void exigirStatus(StatusImportacao esperado) {
        if (status != esperado) {
            throw new IllegalStateException("Importação %d está %s, esperado %s".formatted(id, status, esperado));
        }
    }

    public Long getId() {
        return id;
    }

    public ContaBancaria getConta() {
        return conta;
    }

    public String getNomeArquivo() {
        return nomeArquivo;
    }

    public String getSha256() {
        return sha256;
    }

    public FormatoExtrato getFormato() {
        return formato;
    }

    public StatusImportacao getStatus() {
        return status;
    }

    public String getFiltroQueFalhou() {
        return filtroQueFalhou;
    }

    public LocalDate getPeriodoDe() {
        return periodoDe;
    }

    public LocalDate getPeriodoAte() {
        return periodoAte;
    }

    public Instant getIniciadaEm() {
        return iniciadaEm;
    }

    public Instant getConcluidaEm() {
        return concluidaEm;
    }

    /** Null until the import is recorded. */
    public ResumoImportacao getResumo() {
        return resumo;
    }
}
