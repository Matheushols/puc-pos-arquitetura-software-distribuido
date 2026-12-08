package br.pucminas.volta.mensageria.consumo;

import br.pucminas.volta.eventos.EventoIlegivelException;
import br.pucminas.volta.mensageria.entrega.EntregaDireta;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Where other services deliver events. Internal only: the entry API has no route to it. The answer is sent once
 * the event and every reaction it published were processed, which is what makes the chain synchronous.
 */
@RestController
class CaixaDeEntrada {

    private final ReceptorDeEventos receptor;
    private final List<Assinante> assinantes;

    CaixaDeEntrada(ReceptorDeEventos receptor, List<Assinante> assinantes) {
        this.receptor = receptor;
        this.assinantes = assinantes;
    }

    @PostMapping(EntregaDireta.CAMINHO)
    ResponseEntity<Void> receber(@RequestBody String evento) {
        for (Assinante assinante : assinantes) {
            receptor.receber(evento, assinante.rotas());
        }
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(EventoIlegivelException.class)
    ProblemDetail ilegivel(EventoIlegivelException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(EventoRejeitadoException.class)
    ProblemDetail rejeitado(EventoRejeitadoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }
}
