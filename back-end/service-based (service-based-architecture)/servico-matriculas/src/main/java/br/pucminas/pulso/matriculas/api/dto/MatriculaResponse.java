package br.pucminas.pulso.matriculas.api.dto;

import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.StatusMatricula;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MatriculaResponse(Long id, Long alunoId, Long planoId, Long unidadeBaseId, StatusMatricula status,
                                LocalDate inicio, int diaVencimento, LocalDate fimFidelidade, int diasCongelados,
                                LocalDate encerradaEm, BigDecimal multaCancelamento) {

    public static MatriculaResponse de(Matricula matricula) {
        return new MatriculaResponse(matricula.getId(), matricula.getAlunoId(), matricula.getPlano().getId(),
                matricula.getUnidadeBaseId(), matricula.getStatus(), matricula.getInicio(),
                matricula.getDiaVencimento(), matricula.getFimFidelidade(), matricula.getDiasCongelados(),
                matricula.getEncerradaEm(), matricula.getMultaCancelamento());
    }
}
