package br.pucminas.hospeda.api.filtros;

import br.pucminas.hospeda.api.erros.Problemas;
import br.pucminas.hospeda.api.erros.TipoDeProblema;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.persistencia.ParceiroRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Section 8.2: the gateway checks the API key and sends {@code X-Consumer-Username}. The API trusts this header
 * only because its port is not reachable from outside the Docker network; every request comes through the gateway.
 * The public routes ignore it. APISIX consumer names only take letters, digits and underscores, so the gateway
 * knows {@code viaje_minas} for the partner {@code viaje-minas}.
 */
@Component
@Order(2)
public class FiltroEscopoParceiro extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Consumer-Username";
    public static final String ATRIBUTO = FiltroEscopoParceiro.class.getName() + ".consumidor";

    private final ParceiroRepository parceiros;
    private final Problemas problemas;

    FiltroEscopoParceiro(ParceiroRepository parceiros, Problemas problemas) {
        this.parceiros = parceiros;
        this.problemas = problemas;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        String caminho = req.getRequestURI();
        boolean protegido = caminho.startsWith("/v1/") || caminho.startsWith("/admin/");
        return !protegido || caminho.startsWith("/v1/publico/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain cadeia)
            throws ServletException, IOException {
        Optional<Parceiro> consumidor = Optional.ofNullable(req.getHeader(CABECALHO))
                .filter(nome -> !nome.isBlank())
                .map(nome -> nome.replace('_', '-'))
                .flatMap(parceiros::buscar);
        if (consumidor.isEmpty()) {
            problemas.escrever(resp, problemas.criar(TipoDeProblema.NAO_AUTENTICADO,
                    "Envie a chave de API no cabeçalho apikey.", req));
            return;
        }
        if (req.getRequestURI().startsWith("/admin/") && !consumidor.get().ehOperacao()) {
            problemas.escrever(resp, problemas.criar(TipoDeProblema.FORA_DO_ESCOPO,
                    "As rotas administrativas são só da operação da Hospeda.", req));
            return;
        }
        req.setAttribute(ATRIBUTO, consumidor.get());
        cadeia.doFilter(req, resp);
    }
}
