package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.reserva.RespostaCancelamento;
import br.pucminas.bloco.casosdeuso.reserva.SaidaCancelamento;
import br.pucminas.bloco.entidades.StatusReserva;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public class ApresentadorCancelamentoJson extends ApresentadorJson implements SaidaCancelamento {

    record CancelamentoJson(String id, String area, LocalDate dia, String status, BigDecimal taxaMantida,
                            boolean estornoNoProximoBoleto) {
    }

    @Override
    public void apresentar(RespostaCancelamento r) {
        responder(HttpStatus.OK, new CancelamentoJson(r.id().toString(), r.area().name(), r.dia(),
                r.status().name(), valor(r.taxaMantida()), r.estornoNoProximoBoleto()));
    }

    @Override
    public void reservaNaoCancelavel(StatusReserva status) {
        problema(HttpStatus.CONFLICT, "reserva-nao-cancelavel", "A reserva está " + status
                + " e não pode ser cancelada");
    }
}
