package br.pucminas.aval.entrada;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Checks the API key of every non-public route. The key itself never reaches the services. */
@Component
public class AutenticacaoFilter implements GlobalFilter, Ordered {

    static final String CHAVE = "X-Api-Key";
    static final String ATRIBUTO_CLIENTE = AutenticacaoFilter.class.getName() + ".cliente";

    private final Clientes clientes;

    public AutenticacaoFilter(Clientes clientes) {
        this.clientes = clientes;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange troca, GatewayFilterChain cadeia) {
        String caminho = troca.getRequest().getPath().value();
        if (RotasPublicas.interna(caminho)) {
            // Section 17: the internal APIs exist only inside the network, whatever key is presented.
            return Problemas.responder(troca, HttpStatus.NOT_FOUND, "Não encontrado",
                    "Rota não disponível na API de entrada.");
        }
        if (RotasPublicas.publica(caminho)) {
            return cadeia.filter(semChave(troca));
        }
        var cliente = clientes.daChave(troca.getRequest().getHeaders().getFirst(CHAVE));
        if (cliente.isEmpty()) {
            return Problemas.responder(troca, HttpStatus.UNAUTHORIZED, "Não autenticado",
                    "Chave de API ausente ou inválida.");
        }
        if (!cliente.get().tipo().permite(caminho)) {
            return Problemas.responder(troca, HttpStatus.FORBIDDEN, "Acesso negado",
                    "Este cliente não pode acessar " + caminho + ".");
        }
        troca.getAttributes().put(ATRIBUTO_CLIENTE, cliente.get());
        return cadeia.filter(semChave(troca));
    }

    private static ServerWebExchange semChave(ServerWebExchange troca) {
        return troca.mutate().request(pedido -> pedido.headers(cabecalhos -> cabecalhos.remove(CHAVE))).build();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
