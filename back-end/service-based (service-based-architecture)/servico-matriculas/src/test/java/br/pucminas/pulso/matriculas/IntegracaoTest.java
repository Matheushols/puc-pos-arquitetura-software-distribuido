package br.pucminas.pulso.matriculas;

import br.pucminas.pulso.banco.BancoPulso;
import br.pucminas.pulso.banco.Servico;
import br.pucminas.pulso.matriculas.persistencia.FinanceiroClient;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** The service against the shared database, connected as svc_matriculas. Financeiro is replaced by a mock. */
@SpringBootTest(properties = "pulso.agendamento.habilitado=false")
@AutoConfigureMockMvc
@Import(IntegracaoTest.Relogio.class)
public abstract class IntegracaoTest {

    protected static final BancoPulso BANCO = BancoPulso.iniciar();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected RelogioDeTeste relogio;

    @MockitoBean
    protected FinanceiroClient financeiro;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", BANCO::url);
        registro.add("spring.datasource.username", Servico.MATRICULAS::usuario);
        registro.add("spring.datasource.password", Servico.MATRICULAS::senha);
    }

    @BeforeEach
    void limparBanco() {
        BANCO.executarComoAdmin("truncate matriculas.congelamento, matriculas.matricula, comum.aluno, "
                + "financeiro.mensalidade restart identity cascade");
        relogio.ajustar(LocalDateTime.of(2026, 11, 10, 9, 0));
        when(financeiro.gerarPrimeiraCobranca(any())).thenReturn(true);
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
