package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.reserva.CancelarReserva;
import br.pucminas.bloco.casosdeuso.reserva.PedidoCancelamento;
import br.pucminas.bloco.casosdeuso.reserva.PedidoReserva;
import br.pucminas.bloco.casosdeuso.reserva.ReservarAreaComum;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** RF07 and RF08. */
@RestController
public class ReservaController {

    record ReservaInformada(String area, String dia) {
    }

    private final ReservarAreaComum reservarAreaComum;
    private final CancelarReserva cancelarReserva;

    public ReservaController(ReservarAreaComum reservarAreaComum, CancelarReserva cancelarReserva) {
        this.reservarAreaComum = reservarAreaComum;
        this.cancelarReserva = cancelarReserva;
    }

    @PostMapping("/api/v1/unidades/{unidade}/reservas")
    public ResponseEntity<?> reservar(Solicitante solicitante, @PathVariable String unidade,
                                      @RequestBody ReservaInformada corpo) {
        var apresentador = new ApresentadorReservaJson();
        reservarAreaComum.executar(new PedidoReserva(solicitante, Entradas.unidade(unidade),
                Entradas.area(corpo.area()), Entradas.data(corpo.dia())), apresentador);
        return apresentador.resposta();
    }

    @DeleteMapping("/api/v1/reservas/{reserva}")
    public ResponseEntity<?> cancelar(Solicitante solicitante, @PathVariable String reserva) {
        var apresentador = new ApresentadorCancelamentoJson();
        cancelarReserva.executar(new PedidoCancelamento(solicitante, Entradas.reserva(reserva)), apresentador);
        return apresentador.resposta();
    }
}
