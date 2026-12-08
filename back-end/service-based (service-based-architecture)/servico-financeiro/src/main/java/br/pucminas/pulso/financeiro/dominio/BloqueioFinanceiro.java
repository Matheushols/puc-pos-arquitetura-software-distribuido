package br.pucminas.pulso.financeiro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** RN19: a student blocked for non-payment. Open while fim is null. */
@Entity
@Table(schema = "financeiro", name = "bloqueio_financeiro")
public class BloqueioFinanceiro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aluno_id", nullable = false)
    private Long alunoId;

    @Column(nullable = false)
    private Instant inicio;

    private Instant fim;

    @Column(name = "mensalidade_id", nullable = false)
    private Long mensalidadeId;

    protected BloqueioFinanceiro() {
    }

    public BloqueioFinanceiro(Long alunoId, Long mensalidadeId, Instant inicio) {
        this.alunoId = alunoId;
        this.mensalidadeId = mensalidadeId;
        this.inicio = inicio;
    }

    public void encerrar(Instant agora) {
        this.fim = agora;
    }

    public Long getId() {
        return id;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public Long getMensalidadeId() {
        return mensalidadeId;
    }
}
