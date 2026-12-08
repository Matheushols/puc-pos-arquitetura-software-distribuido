package br.pucminas.pulso.financeiro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Read-only view published by Matriculas (section 8.3). Financeiro maps only the columns it uses.
 * Due dates follow RN03 and are pushed by the days of the freezes already started (RN04).
 */
@Entity
@Immutable
@Table(schema = "matriculas", name = "vw_matricula_vigente")
public class MatriculaVigente {

    @Id
    @Column(name = "matricula_id")
    private Long matriculaId;

    @Column(name = "aluno_id")
    private Long alunoId;

    private String status;

    @Column(name = "valor_mensal")
    private BigDecimal valorMensal;

    private LocalDate inicio;

    @Column(name = "dia_vencimento")
    private int diaVencimento;

    @Column(name = "dias_congelados")
    private int diasCongelados;

    protected MatriculaVigente() {
    }

    public MatriculaVigente(Long matriculaId, Long alunoId, String status, BigDecimal valorMensal, LocalDate inicio,
                            int diaVencimento, int diasCongelados) {
        this.matriculaId = matriculaId;
        this.alunoId = alunoId;
        this.status = status;
        this.valorMensal = valorMensal;
        this.inicio = inicio;
        this.diaVencimento = diaVencimento;
        this.diasCongelados = diasCongelados;
    }

    /** Fee 1 is due on the enrollment day; the others on the due day of each month, pushed by frozen days. */
    public LocalDate vencimentoDaMensalidade(int numero) {
        if (numero == 1) {
            return inicio;
        }
        return YearMonth.from(inicio).plusMonths(numero - 1L).atDay(diaVencimento).plusDays(diasCongelados);
    }

    /** Waiting for the first charge, the enrollment has no fee yet: Matriculas asks for it (section 10). */
    public boolean cobravel() {
        return !"AGUARDANDO_COBRANCA".equals(status);
    }

    public Long getMatriculaId() {
        return matriculaId;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public BigDecimal getValorMensal() {
        return valorMensal;
    }
}
