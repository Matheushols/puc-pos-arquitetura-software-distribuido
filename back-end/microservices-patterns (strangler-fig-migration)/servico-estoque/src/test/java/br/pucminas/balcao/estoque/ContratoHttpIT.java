package br.pucminas.balcao.estoque;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.estoque.consulta.AtrasoDoCdc;
import br.pucminas.balcao.estoque.consulta.DiretorioDeLojas;
import br.pucminas.balcao.estoque.legado.OuvintesDoLegado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;

import java.time.Instant;
import java.util.List;

/** Section 13.5: the contracts of the BFF and of Pedidos against the real API of this service. */
@Provider("estoque")
@PactFolder("../contratos/pacts")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.kafka.listener.auto-startup=false", "balcao.lojas-url=http://localhost:1",
                      "balcao.monolito-url=http://localhost:1"})
class ContratoHttpIT extends Infra {

    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @Autowired
    DiretorioDeLojas lojas;
    @Autowired
    OuvintesDoLegado legado;
    @Autowired
    AtrasoDoCdc atraso;
    @LocalServerPort
    int porta;

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registro) {
        REDIS.start();
        registro.add("spring.data.redis.host", REDIS::getHost);
        registro.add("spring.data.redis.port", REDIS::getFirstMappedPort);
    }

    @BeforeEach
    void alvo(PactVerificationContext contexto) {
        contexto.setTarget(new HttpTestTarget("localhost", porta));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verificar(PactVerificationContext contexto) {
        contexto.verifyInteraction();
    }

    @State("a loja 12 tem Arteris")
    void arterisNaAldeota() {
        lojas.gravar(List.of(new DiretorioDeLojas.Loja(12, "Balcão Aldeota", -3.739074, -38.491349)));
        legado.produto(mudanca("{\"cd_ean\":\"7891000100103\",\"fl_fracionado\":\"N\",\"qt_por_caixa\":1}"));
        legado.estoque(mudanca("""
                {"cd_loja":12,"cd_ean":"7891000100103","qt_atual":"7.0000","qt_reservada_web":"0.0000"}"""));
        atraso.batimento(Instant.now());
    }

    private static String mudanca(String linha) {
        return "{\"before\":null,\"after\":%s,\"op\":\"u\",\"source\":{\"lsn\":%d,\"ts_ms\":%d}}"
                .formatted(linha, System.nanoTime(), System.currentTimeMillis());
    }
}
