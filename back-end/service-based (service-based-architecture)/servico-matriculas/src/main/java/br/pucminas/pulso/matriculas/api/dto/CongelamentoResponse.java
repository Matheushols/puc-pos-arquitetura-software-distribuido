package br.pucminas.pulso.matriculas.api.dto;

import br.pucminas.pulso.matriculas.dominio.Congelamento;

import java.time.LocalDate;

public record CongelamentoResponse(Long id, Long matriculaId, LocalDate inicio, LocalDate fim, int dias, String motivo) {

    public static CongelamentoResponse de(Congelamento congelamento) {
        return new CongelamentoResponse(congelamento.getId(), congelamento.getMatriculaId(), congelamento.getInicio(),
                congelamento.getFim(), congelamento.periodo().dias(), congelamento.getMotivo());
    }
}
