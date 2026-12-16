package br.pucminas.hospeda.api.erros;

import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/** Builds the Problem Details of section 18, both for controllers and for the filters that answer before them. */
@Component
public class Problemas {

    private final String base;
    private final ObjectMapper json;

    Problemas(PropriedadesHospeda propriedades, ObjectMapper json) {
        this.base = propriedades.api().problemas();
        this.json = json;
    }

    public ProblemDetail criar(TipoDeProblema tipo, String detalhe, HttpServletRequest requisicao) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(tipo.status(), detalhe);
        problema.setType(URI.create(base + tipo.slug()));
        problema.setTitle(tipo.titulo());
        problema.setInstance(URI.create(requisicao.getRequestURI()));
        return problema;
    }

    /** For the servlet filters, which run outside Spring MVC. */
    public void escrever(HttpServletResponse resposta, ProblemDetail problema) throws IOException {
        resposta.setStatus(problema.getStatus());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(resposta.getOutputStream(), problema);
    }
}
