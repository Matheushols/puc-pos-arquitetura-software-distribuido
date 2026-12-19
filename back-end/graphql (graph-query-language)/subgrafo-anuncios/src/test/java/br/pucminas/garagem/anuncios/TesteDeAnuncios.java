package br.pucminas.garagem.anuncios;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import br.pucminas.garagem.plataforma.teste.Pedidos;
import br.pucminas.garagem.plataforma.teste.PostgresDeTeste;
import br.pucminas.garagem.plataforma.teste.RedisDeTeste;

/** The whole subgraph with real PostgreSQL and Redis, called over HTTP like the gateway does. */
@SpringBootTest(properties = "garagem.contagem-na-resposta=true")
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
public abstract class TesteDeAnuncios {

    protected static final UUID PAMPULHA = vendedor(101);
    protected static final UUID RENATO = vendedor(107);
    protected static final UUID DIEGO = vendedor(109);

    @Autowired
    protected HttpGraphQlTester visitante;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry propriedades) {
        PostgresDeTeste.registrar(propriedades);
        RedisDeTeste.registrar(propriedades);
    }

    protected HttpGraphQlTester lojista(UUID vendedor) {
        return Pedidos.como(visitante, new UUID(1, vendedor.getLeastSignificantBits()), "lojista", vendedor);
    }

    protected HttpGraphQlTester particular(UUID vendedor) {
        return Pedidos.como(visitante, new UUID(1, vendedor.getLeastSignificantBits()), "particular", vendedor);
    }

    protected HttpGraphQlTester moderador() {
        return Pedidos.como(visitante, new UUID(1, 1), "moderador", null);
    }

    protected static UUID vendedor(int numero) {
        return UUID.fromString("00000000-0000-4000-8000-000000000" + numero);
    }
}
