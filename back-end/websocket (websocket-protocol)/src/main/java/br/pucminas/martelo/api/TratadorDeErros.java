package br.pucminas.martelo.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;

@RestControllerAdvice
class TratadorDeErros extends ResponseEntityExceptionHandler {

    @ExceptionHandler
    ProblemDetail tratar(ErroDePregao erro) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status(erro.codigo()), erro.getMessage());
        problema.setProperty("codigo", erro.codigo().name());
        return problema;
    }

    private static HttpStatus status(CodigoErro codigo) {
        return switch (codigo) {
            case LEILAO_NAO_ENCONTRADO, LOTE_NAO_ENCONTRADO, HABILITACAO_NAO_ENCONTRADA -> HttpStatus.NOT_FOUND;
            case OUTRO_LOTE_EM_PREGAO, LOTE_JA_CADASTRADO, ESTADO_INVALIDO -> HttpStatus.CONFLICT;
            case NAO_HABILITADO, SEM_PERMISSAO -> HttpStatus.FORBIDDEN;
            case MENSAGEM_INVALIDA, FORA_DO_LEILAO -> HttpStatus.BAD_REQUEST;
        };
    }
}
