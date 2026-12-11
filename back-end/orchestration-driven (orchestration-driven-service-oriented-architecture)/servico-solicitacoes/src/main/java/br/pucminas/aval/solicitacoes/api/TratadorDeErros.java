package br.pucminas.aval.solicitacoes.api;

import br.pucminas.aval.comum.erros.TratadorDeErrosComum;
import br.pucminas.aval.solicitacoes.dominio.OfertaExpiradaException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TratadorDeErros {

    @ExceptionHandler(OfertaExpiradaException.class)
    ProblemDetail ofertaExpirada(OfertaExpiradaException e) {
        return TratadorDeErrosComum.problema(HttpStatus.GONE, "Oferta expirada", e.getMessage());
    }
}
