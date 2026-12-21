package br.pucminas.largada.plataforma.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Map;

/** Section 20: an operation of a channel needs that channel's key. A missing key is refused, never allowed. */
public class ChavesDeCanal implements HandlerInterceptor {

    public static final String CABECALHO = "X-Chave";

    private final Map<String, String> chaves;

    public ChavesDeCanal(Map<String, String> chaves) {
        this.chaves = chaves;
    }

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object alvo) throws Exception {
        if (!(alvo instanceof HandlerMethod metodo) || !metodo.hasMethodAnnotation(ExigeCanal.class)) {
            return true;
        }
        Canal canal = metodo.getMethodAnnotation(ExigeCanal.class).value();
        if (confere(chaves.get(canal.name().toLowerCase(Locale.ROOT)), pedido.getHeader(CABECALHO))) {
            return true;
        }
        resposta.setStatus(HttpStatus.UNAUTHORIZED.value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.getWriter().write("""
                {"type":"/problemas/chave-de-canal","status":401,"detail":"Chave do canal %s ausente ou errada."}"""
                .formatted(canal.name().toLowerCase(Locale.ROOT)));
        return false;
    }

    private static boolean confere(String esperada, String recebida) {
        if (esperada == null || esperada.isBlank() || recebida == null) {
            return false;
        }
        return MessageDigest.isEqual(esperada.getBytes(StandardCharsets.UTF_8), recebida.getBytes(StandardCharsets.UTF_8));
    }
}
