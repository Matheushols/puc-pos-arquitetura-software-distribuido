package br.pucminas.hospeda.api.filtros;

import br.pucminas.hospeda.api.erros.Problemas;
import br.pucminas.hospeda.api.erros.TipoDeProblema;
import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Section 9.6: a replaced version stays up for 12 months with the {@code Deprecation} (RFC 9745) and
 * {@code Sunset} (RFC 8594) headers, and answers 410 after the sunset date. Also the maintenance switch (503).
 */
@Component
@Order(1)
class FiltroCicloDeVida extends OncePerRequestFilter {

    private static final Pattern VERSAO = Pattern.compile("^/(v\\d+)(/.*)?$");

    private final PropriedadesHospeda.Api api;
    private final Problemas problemas;
    private final Clock relogio;

    FiltroCicloDeVida(PropriedadesHospeda propriedades, Problemas problemas, Clock relogio) {
        this.api = propriedades.api();
        this.problemas = problemas;
        this.relogio = relogio;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain cadeia)
            throws ServletException, IOException {
        Matcher caminho = VERSAO.matcher(req.getRequestURI());
        if (!caminho.matches()) {
            cadeia.doFilter(req, resp);
            return;
        }
        if (api.manutencao()) {
            resp.setHeader(HttpHeaders.RETRY_AFTER, "120");
            problemas.escrever(resp, problemas.criar(TipoDeProblema.INDISPONIVEL_TEMPORARIAMENTE,
                    "A API está em manutenção. Tente de novo em alguns minutos.", req));
            return;
        }
        PropriedadesHospeda.Versao versao = api.versao(caminho.group(1));
        if (versao != null && !anunciarCicloDeVida(versao, req, resp)) {
            return;
        }
        cadeia.doFilter(req, resp);
    }

    /** Returns false when the version is already switched off and the 410 was written. */
    private boolean anunciarCicloDeVida(PropriedadesHospeda.Versao versao, HttpServletRequest req,
                                        HttpServletResponse resp) throws IOException {
        Instant agora = relogio.instant();
        if (versao.sunset() != null) {
            resp.setHeader("Sunset", dataHttp(versao.sunset().toInstant()));
            if (!agora.isBefore(versao.sunset().toInstant())) {
                ProblemDetail problema = problemas.criar(TipoDeProblema.VERSAO_DESLIGADA,
                        "Esta versão da API foi desligada. Migre para a versão indicada no cabeçalho Link.", req);
                anunciarSucessora(versao, resp);
                problemas.escrever(resp, problema);
                return false;
            }
        }
        if (versao.deprecacao() != null && !agora.isBefore(versao.deprecacao().toInstant())) {
            resp.setHeader("Deprecation", "@" + versao.deprecacao().toEpochSecond());
            anunciarSucessora(versao, resp);
        }
        return true;
    }

    private static void anunciarSucessora(PropriedadesHospeda.Versao versao, HttpServletResponse resp) {
        if (versao.sucessora() != null) {
            resp.setHeader(HttpHeaders.LINK, "</" + versao.sucessora() + ">; rel=\"successor-version\"");
        }
    }

    private static String dataHttp(Instant instante) {
        return DateTimeFormatter.RFC_1123_DATE_TIME.format(instante.atOffset(ZoneOffset.UTC));
    }
}
