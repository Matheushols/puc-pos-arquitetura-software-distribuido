package br.pucminas.pulso.matriculas.api.dto;

import br.pucminas.pulso.matriculas.negocio.SimulacaoCancelamento;

import java.math.BigDecimal;

public record SimulacaoCancelamentoResponse(Long matriculaId, boolean dentroDaFidelidade, int mensalidadesRestantes,
                                            BigDecimal valorRestante, BigDecimal multa) {

    public static SimulacaoCancelamentoResponse de(Long matriculaId, SimulacaoCancelamento simulacao) {
        return new SimulacaoCancelamentoResponse(matriculaId, simulacao.dentroDaFidelidade(),
                simulacao.mensalidadesRestantes(), simulacao.valorRestante(), simulacao.multa());
    }
}
