package br.pucminas.martelo.tempo_real.ws;

import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import br.pucminas.martelo.seguranca.Tiquetes;
import br.pucminas.martelo.tempo_real.PropriedadesTempoReal;
import br.pucminas.martelo.tempo_real.protocolo.Protocolo;
import br.pucminas.martelo.tempo_real.sessoes.SaidaDaInstancia;

/**
 * Origin, version and ticket, in this order, so a refused page does not burn the ticket. A bad ticket is not
 * refused here: the browser hides the HTTP status of a failed handshake, and the app needs to read the 4001.
 */
@Component
class InterceptorHandshake implements HandshakeInterceptor {

    static final String IDENTIDADE = "martelo.identidade";
    private static final Logger LOG = LoggerFactory.getLogger(InterceptorHandshake.class);

    private final Set<String> origens;
    private final Tiquetes tiquetes;
    private final SaidaDaInstancia saida;

    InterceptorHandshake(PropriedadesTempoReal propriedades, Tiquetes tiquetes, SaidaDaInstancia saida) {
        this.origens = Set.copyOf(propriedades.origens());
        this.tiquetes = tiquetes;
        this.saida = saida;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest pedido, ServerHttpResponse resposta, WebSocketHandler manipulador,
                                   Map<String, Object> atributos) {
        if (saida.emAndamento()) {
            return recusar(resposta, HttpStatus.SERVICE_UNAVAILABLE);
        }
        String origem = pedido.getHeaders().getOrigin();
        if (origem == null || !origens.contains(origem)) {
            LOG.warn("conexão recusada: origem {}", origem);
            return recusar(resposta, HttpStatus.FORBIDDEN);
        }
        if (!new WebSocketHttpHeaders(pedido.getHeaders()).getSecWebSocketProtocol().contains(Protocolo.VERSAO)) {
            return recusar(resposta, HttpStatus.BAD_REQUEST);
        }
        tiquetes.resgatar(tiquete(pedido)).ifPresent(identidade -> atributos.put(IDENTIDADE, identidade));
        return true;
    }

    private static String tiquete(ServerHttpRequest pedido) {
        return UriComponentsBuilder.fromUri(pedido.getURI()).build().getQueryParams().getFirst("ticket");
    }

    private static boolean recusar(ServerHttpResponse resposta, HttpStatus status) {
        resposta.setStatusCode(status);
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest pedido, ServerHttpResponse resposta, WebSocketHandler manipulador,
                               Exception erro) {
        // nothing to undo
    }
}
