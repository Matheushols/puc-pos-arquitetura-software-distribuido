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
        BANCO.executarComoAdmin("truncate financeiro.bloqueio_financeiro, financeiro.pagamento, financeiro.mensalidade, "
                + "matriculas.congelamento, matriculas.matricula, comum.aluno restart identity cascade");
        relogio.ajustar(LocalDateTime.of(2026, 11, 10, 9, 0));
    }

    /** Arranges an enrollment in Matriculas' schema, as Matriculas would have written it. */
    protected static void matriculaNoEsquemaDoMatriculas(long alunoId, long matriculaId, long planoId, String inicio,
                                                         String status) {
        BANCO.executarComoAdmin("""
                insert into comum.aluno (id, nome, cpf, email, nascimento, codigo_carteirinha)
                values (%d, 'Aluno %d', lpad('%d', 11, '0'), 'a@a', '1990-01-01', 'C%d');
                insert into matriculas.matricula (id, aluno_id, plano_id, unidade_base_id, status, inicio, dia_vencimento)
                values (%d, %d, %d, 1, '%s', '%s', extract(day from date '%s')::int);
                """.formatted(alunoId, alunoId, alunoId, alunoId, matriculaId, alunoId, planoId, status, inicio, inicio));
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
