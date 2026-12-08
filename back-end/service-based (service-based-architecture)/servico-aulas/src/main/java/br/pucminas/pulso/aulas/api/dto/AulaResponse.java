package br.pucminas.pulso.aulas.api.dto;

import br.pucminas.pulso.aulas.dominio.Aula;
import br.pucminas.pulso.aulas.negocio.AulaNaGrade;

import java.time.Instant;

public record AulaResponse(Long id, String modalidade, Long unidadeId, String professor, Instant inicio, int capacidade,
                           int vagas, int fila, String status) {

    public static AulaResponse de(AulaNaGrade naGrade) {
        Aula aula = naGrade.aula();
        return new AulaResponse(aula.getId(), aula.getModalidade().getNome(), aula.getUnidadeId(), aula.getProfessor(),
                aula.getInicio(), aula.getCapacidade(), naGrade.vagas(), naGrade.fila(), aula.getStatus());
    }
}
