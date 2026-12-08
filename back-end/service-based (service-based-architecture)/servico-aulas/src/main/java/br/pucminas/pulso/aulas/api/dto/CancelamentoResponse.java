package br.pucminas.pulso.aulas.api.dto;

import br.pucminas.pulso.aulas.negocio.ResultadoCancelamento;

/** The cancelled reservation, whether it counted as an absence, and who was promoted from the queue (if anyone). */
public record CancelamentoResponse(ReservaResponse reserva, boolean contouFalta, ReservaResponse promovida) {

    public static CancelamentoResponse de(ResultadoCancelamento resultado) {
        return new CancelamentoResponse(ReservaResponse.de(resultado.cancelada()), resultado.contouFalta(),
                resultado.promovida().map(ReservaResponse::de).orElse(null));
    }
}
