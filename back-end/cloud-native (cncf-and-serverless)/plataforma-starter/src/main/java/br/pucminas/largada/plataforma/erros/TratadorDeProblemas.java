package br.pucminas.largada.plataforma.erros;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class TratadorDeProblemas {

    @ExceptionHandler
    ResponseEntity<ProblemDetail> problema(Problema erro) {
        return erro.resposta();
    }
}
