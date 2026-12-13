package br.pucminas.navalha.web;

import br.pucminas.navalha.modelo.excecoes.AcessoNegadoException;
import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;

/**
 * Section 17: errors are pages, or, for HTMX, an alert fragment put in the page's alert area with the right HTTP
 * code. Technical details go to the log, never to the screen.
 */
@ControllerAdvice
class ErrosWebHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ErrosWebHandler.class);

    @ExceptionHandler({RecursoNaoEncontradoException.class, NoResourceFoundException.class})
    ModelAndView naoEncontrado(Exception e, HttpServletRequest requisicao, HttpServletResponse resposta) {
        return responder(HttpStatus.NOT_FOUND, "Não encontramos o que você procurou.", requisicao, resposta);
    }

    @ExceptionHandler(AcessoNegadoException.class)
    ModelAndView acessoNegado(AcessoNegadoException e, HttpServletRequest requisicao, HttpServletResponse resposta) {
        return responder(HttpStatus.FORBIDDEN, "Você não tem acesso a esta página.", requisicao, resposta);
    }

    @ExceptionHandler(RegraNegocioException.class)
    ModelAndView regra(RegraNegocioException e, HttpServletRequest requisicao, HttpServletResponse resposta) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage(), requisicao, resposta);
    }

    @ExceptionHandler({TypeMismatchException.class, MissingServletRequestParameterException.class})
    ModelAndView requisicaoInvalida(Exception e, HttpServletRequest requisicao, HttpServletResponse resposta) {
        return responder(HttpStatus.BAD_REQUEST, "O endereço tem um parâmetro inválido.", requisicao, resposta);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ModelAndView metodo(Exception e, HttpServletRequest requisicao, HttpServletResponse resposta) {
        return responder(HttpStatus.METHOD_NOT_ALLOWED, "Esta ação não existe.", requisicao, resposta);
    }

    @ExceptionHandler(Exception.class)
    ModelAndView inesperado(Exception e, HttpServletRequest requisicao, HttpServletResponse resposta) {
        LOG.error("Erro inesperado em {} {}", requisicao.getMethod(), requisicao.getRequestURI(), e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "Algo deu errado do nosso lado. Tente de novo em instantes.",
                requisicao, resposta);
    }

    private static ModelAndView responder(HttpStatus status, String mensagem, HttpServletRequest requisicao,
                                          HttpServletResponse resposta) {
        if (Htmx.requisicao(requisicao)) {
            resposta.setHeader("HX-Retarget", "#avisos");
            resposta.setHeader("HX-Reswap", "innerHTML");
            return new ModelAndView("fragmentos/alerta :: alerta", Map.of("mensagem", mensagem), status);
        }
        String pagina = status == HttpStatus.UNPROCESSABLE_ENTITY ? "erro/regra" : ConfiguracaoWeb.pagina(status);
        return new ModelAndView(pagina, Map.of("mensagem", mensagem), status);
    }
}
