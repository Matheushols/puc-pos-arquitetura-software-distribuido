package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.modelo.Json;
import br.pucminas.plateia.unidade.grade.Grade;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Until the data reader loads the grid and marks it ready, the sale answers 503 with Retry-After (section 16). */
@Component
public class FiltroGradePronta extends OncePerRequestFilter {

    private final Grade grade;

    public FiltroGradePronta(Grade grade) {
        this.grade = grade;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        return !requisicao.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        if (grade.pronta()) {
            cadeia.doFilter(requisicao, resposta);
            return;
        }
        resposta.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        resposta.setHeader(HttpHeaders.RETRY_AFTER, "5");
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.setCharacterEncoding("UTF-8");
        Json.MAPPER.writeValue(resposta.getWriter(), TratadorErros.problema(HttpStatus.SERVICE_UNAVAILABLE,
                "grade-carregando", "Venda abrindo, tente em instantes",
                "A grade de dados ainda está sendo carregada pelo leitor."));
    }
}
