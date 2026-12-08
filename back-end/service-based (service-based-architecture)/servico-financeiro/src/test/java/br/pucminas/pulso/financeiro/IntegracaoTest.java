package br.pucminas.pulso.financeiro;

import br.pucminas.pulso.banco.BancoPulso;
import br.pucminas.pulso.banco.Servico;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

/** The service against the shared database, connected as svc_financeiro. */
@SpringBootTest(properties = {"pulso.agendamento.habilitado=false", "pulso.webhook.segredo-hmac=segredo-de-teste"})
@AutoConfigureMockMvc
@Import(IntegracaoTest.Relogio.class)
public abstract class IntegracaoTest {

    protected static final BancoPulso BANCO = BancoPulso.iniciar();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected RelogioDeTeste relogio;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", BANCO::url);
        registro.add("spring.datasource.username", Servico.FINANCEIRO::usuario);
        registro.add("spring.datasource.password", Servico.FINANCEIRO::senha);
    }

    @BeforeEach
    void limparBanco() {
        BANCO.executarComoAdmin("truncate financeiro.bloqueio_financeiro, financeiro.pagamento, financeiro.mensalidade "
                + "restart identity cascade");
        relogio.ajustar(LocalDateTime.of(2026, 11, 10, 9, 0));
    }

    @TestConfiguration
    static class Relogio {

        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste();
        }
    }
}
