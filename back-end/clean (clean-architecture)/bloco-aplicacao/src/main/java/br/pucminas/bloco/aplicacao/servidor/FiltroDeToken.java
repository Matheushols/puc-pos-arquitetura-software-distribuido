package br.pucminas.bloco.aplicacao.servidor;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** {@code Authorization: Bearer <token>}: the request is made by the {@link Solicitante} the token belongs to. */
class FiltroDeToken extends OncePerRequestFilter {

    private static final String PREFIXO = "Bearer ";

    private final AutenticadorDeToken autenticador;

    FiltroDeToken(AutenticadorDeToken autenticador) {
        this.autenticador = autenticador;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String cabecalho = pedido.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecalho != null && cabecalho.startsWith(PREFIXO)) {
            Optional<Solicitante> solicitante = autenticador.autenticar(cabecalho.substring(PREFIXO.length()));
            solicitante.ifPresent(s -> SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(s, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + s.papel())))));
        }
        cadeia.doFilter(pedido, resposta);
    }
}
