package br.pucminas.trilha.plataforma.rastreamento;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/** Takes the correlation id the gateway sends (or creates one) and keeps it for the events and the logs. */
public class FiltroDeCorrelacao extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        UUID id = lerOuCriar(pedido.getHeader(Correlacao.CABECALHO));
        resposta.setHeader(Correlacao.CABECALHO, id.toString());
        MDC.put("correlacaoId", id.toString());
        Correlacao.definir(id);
        try {
            cadeia.doFilter(pedido, resposta);
        } finally {
            Correlacao.limpar();
            MDC.remove("correlacaoId");
        }
    }

    private static UUID lerOuCriar(String valor) {
        try {
            return valor == null ? UUID.randomUUID() : UUID.fromString(valor);
        } catch (IllegalArgumentException e) {
            return UUID.randomUUID();
        }
    }
}
