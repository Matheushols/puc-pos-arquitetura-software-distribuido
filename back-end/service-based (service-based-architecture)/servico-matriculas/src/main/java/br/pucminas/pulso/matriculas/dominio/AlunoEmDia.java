package br.pucminas.pulso.matriculas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Read-only view published by Financeiro (section 8.3). Only students with monthly fees have a row. */
@Entity
@Immutable
@Table(schema = "financeiro", name = "vw_aluno_em_dia")
public class AlunoEmDia {

    @Id
    @Column(name = "aluno_id")
    private Long alunoId;

    @Column(name = "em_dia")
    private boolean emDia;

    protected AlunoEmDia() {
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public boolean isEmDia() {
        return emDia;
    }
}
