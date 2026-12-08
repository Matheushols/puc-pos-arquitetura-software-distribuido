package br.pucminas.pulso.entrada;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Validates the API key of every routed request (section 14.1). The services trust the client headers
 * set here, so whatever the caller sent under those names is removed first, and the key itself never leaves.
 */
@Component
public class AutenticacaoFilter implements GlobalFilter, Ordered {

    static final String CHAVE = "X-Api-Key";
    static final String CLIENTE = "X-Pulso-Cliente";
    static final String CATRACA = "X-Pulso-Catraca";
    static final String ATRIBUTO_CLIENTE = AutenticacaoFilter.class.getName() + ".cliente";
    /** The OpenAPI documents are public: they describe the API, they do not reach any data. */
    private static final String DOCUMENTACAO = "/documentacao/";

    private final Clientes clientes;

    public AutenticacaoFilter(Clientes clientes) {
        this.clientes = clientes;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange troca, GatewayFilterChain cadeia) {
        if (troca.getRequest().getPath().value().startsWith(DOCUMENTACAO)) {
            return cadeia.filter(troca);
        }
        var cliente = clientes.daChave(troca.getRequest().getHeaders().getFirst(CHAVE));
        if (cliente.isEmpty()) {
            return Problemas.responder(troca, HttpStatus.UNAUTHORIZED, "Não autenticado",
                    "Chave de API ausente ou inválida.");
        }
        String caminho = troca.getRequest().getPath().value();
        if (!cliente.get().tipo().permite(caminho)) {
            return Problemas.responder(troca, HttpStatus.FORBIDDEN, "Acesso negado",
                    "Este cliente não pode acessar " + caminho + ".");
        }
        troca.getAttributes().put(ATRIBUTO_CLIENTE, cliente.get());
        return cadeia.filter(troca.mutate().request(comIdentidade(troca.getRequest(), cliente.get())).build());
    }

    private static ServerHttpRequest comIdentidade(ServerHttpRequest pedido, EntradaProperties.Cliente cliente) {
        return pedido.mutate().headers(cabecalhos -> {
            cabecalhos.remove(CHAVE);
            cabecalhos.remove(CLIENTE);
            cabecalhos.remove(CATRACA);
            cabecalhos.set(CLIENTE, cliente.tipo().name());
            if (cliente.catraca() != null) {
                cabecalhos.set(CATRACA, cliente.catraca());
            }
        }).build();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
