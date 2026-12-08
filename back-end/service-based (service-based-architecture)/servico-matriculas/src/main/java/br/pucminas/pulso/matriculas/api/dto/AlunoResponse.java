package br.pucminas.pulso.matriculas.api.dto;

import br.pucminas.pulso.matriculas.dominio.Aluno;

import java.time.LocalDate;

/** Full student data: only the front desk and Financeiro reach this route (section 6.2). */
public record AlunoResponse(Long id, String nome, String cpf, String email, String telefone, LocalDate nascimento,
                            String codigoCarteirinha) {

    public static AlunoResponse de(Aluno aluno) {
        return new AlunoResponse(aluno.getId(), aluno.getNome(), aluno.getCpf(), aluno.getEmail(), aluno.getTelefone(),
                aluno.getNascimento(), aluno.getCodigoCarteirinha());
    }
}
