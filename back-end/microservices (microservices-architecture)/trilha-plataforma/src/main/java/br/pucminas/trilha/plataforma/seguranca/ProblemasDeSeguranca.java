package br.pucminas.trilha.plataforma.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 401 and 403 written by Spring Security also leave as Problem Details. */
public class ProblemasDeSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(HttpServletRequest pedido, HttpServletResponse resposta, AuthenticationException erro)
            throws IOException {
        resposta.setHeader("WWW-Authenticate", "Bearer");
        escrever(pedido, resposta, HttpStatus.UNAUTHORIZED, "Não autenticado",
                "Token ausente, expirado ou inválido.");
    }

    @Override
    public void handle(HttpServletRequest pedido, HttpServletResponse resposta, AccessDeniedException erro)
            throws IOException {
        escrever(pedido, resposta, HttpStatus.FORBIDDEN, "Acesso negado",
                "O perfil do usuário não permite esta operação.");
    }

    private static void escrever(HttpServletRequest pedido, HttpServletResponse resposta, HttpStatus status,
                                 String titulo, String detalhe) throws IOException {
        resposta.setStatus(status.value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resposta.getWriter().write("""
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s","instance":"%s"}"""
                .formatted(titulo, status.value(), detalhe, pedido.getRequestURI().replace("\"", "")));
    }
}
