package br.pucminas.balcao.pedidos.api;

import br.pucminas.balcao.pedidos.aplicacao.SemDisponivelException;
import br.pucminas.balcao.pedidos.dominio.VendaSomenteNoBalcaoException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

/** Section 19, as Problem Details (RFC 9457). */
@RestControllerAdvice
class TratadorDeErros {

    @ExceptionHandler
    ProblemDetail soNoBalcao(VendaSomenteNoBalcaoException erro) {
        ProblemDetail problema = problema(HttpStatus.UNPROCESSABLE_ENTITY, "venda-somente-no-balcao",
                "Venda somente no balcão", erro.getMessage());
        problema.setProperty("skus", erro.skus());
        return problema;
    }

    @ExceptionHandler
    ProblemDetail semDisponivel(SemDisponivelException erro) {
        ProblemDetail problema = problema(HttpStatus.CONFLICT, "sem-disponivel-na-loja",
                "Sem disponível na loja", erro.getMessage());
        problema.setProperty("sku", erro.sku());
        problema.setProperty("lojasProximas", erro.lojasProximas());
        return problema;
    }

    private static ProblemDetail problema(HttpStatus status, String tipo, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create("/problemas/" + tipo));
        problema.setTitle(titulo);
        return problema;
    }
}
