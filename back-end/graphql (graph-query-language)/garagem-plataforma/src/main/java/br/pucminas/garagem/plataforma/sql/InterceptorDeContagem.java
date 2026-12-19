package br.pucminas.garagem.plataforma.sql;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;

import reactor.core.publisher.Mono;

/** Logs how many SQL statements each operation ran, so an N+1 shows up at once (section 9). */
public final class InterceptorDeContagem implements WebGraphQlInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(InterceptorDeContagem.class);
    private static final int TAMANHO_DO_RESUMO = 200;

    private final boolean contagemNaResposta;

    public InterceptorDeContagem(boolean contagemNaResposta) {
        this.contagemNaResposta = contagemNaResposta;
    }

    @Override
    public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest pedido, Chain cadeia) {
        if (pedido.getDocument().contains("_service")) {
            return cadeia.next(pedido);
        }
        return Mono.defer(() -> {
            AtomicInteger contador = ContadorSql.iniciar();
            return cadeia.next(pedido)
                    .map(resposta -> registrar(pedido, resposta, contador.get()))
                    .doFinally(sinal -> ContadorSql.encerrar());
        });
    }

    private WebGraphQlResponse registrar(WebGraphQlRequest pedido, WebGraphQlResponse resposta, int consultas) {
        LOG.info("consultas SQL={} documento={}", consultas, resumo(pedido.getDocument()));
        if (!contagemNaResposta) {
            return resposta;
        }
        return resposta.transform(construtor -> construtor.extensions(Map.of("consultasSql", consultas)));
    }

    /** Literals may hold personal data, so they are left out. The variables are never logged. */
    private static String resumo(String documento) {
        String linha = documento.replaceAll("\"[^\"]*\"", "\"...\"").replaceAll("\\s+", " ").trim();
        return linha.length() <= TAMANHO_DO_RESUMO ? linha : linha.substring(0, TAMANHO_DO_RESUMO) + "...";
    }
}
