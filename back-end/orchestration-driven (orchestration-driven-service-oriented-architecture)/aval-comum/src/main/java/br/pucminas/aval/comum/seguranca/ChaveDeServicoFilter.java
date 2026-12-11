package br.pucminas.aval.comum.seguranca;

import br.pucminas.aval.api.Cabecalhos;
import br.pucminas.aval.comum.erros.TratadorDeErrosComum;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Internal routes (/interno/**) only answer callers that know the service key (section 17). The entry API does not
 * route them either: this is the second barrier, for a caller already inside the network.
 */
public class ChaveDeServicoFilter extends OncePerRequestFilter {

    static final String PREFIXO_INTERNO = "/interno/";

    private final byte[] chave;
    private final ObjectMapper json = new ObjectMapper();

    public ChaveDeServicoFilter(String chave) {
        this.chave = chave.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return !pedido.getRequestURI().startsWith(PREFIXO_INTERNO);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String recebida = pedido.getHeader(Cabecalhos.CHAVE_SERVICO);
        if (recebida != null && MessageDigest.isEqual(chave, recebida.getBytes(StandardCharsets.UTF_8))) {
            cadeia.doFilter(pedido, resposta);
            return;
        }
        var problema = TratadorDeErrosComum.problema(HttpStatus.UNAUTHORIZED, "Não autenticado",
                "Rota interna: só serviços com a chave de serviço podem chamar.");
        resposta.setStatus(HttpStatus.UNAUTHORIZED.value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(resposta.getWriter(), problema);
    }
}
