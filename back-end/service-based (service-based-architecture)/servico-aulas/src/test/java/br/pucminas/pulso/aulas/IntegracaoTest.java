package br.pucminas.pulso.aulas;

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

/** The service against the shared database, connected as svc_aulas. Other schemas are arranged as admin. */
@SpringBootTest(properties = "pulso.agendamento.habilitado=false")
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
        registro.add("spring.datasource.username", Servico.AULAS::usuario);
        registro.add("spring.datasource.password", Servico.AULAS::senha);
    }

    @BeforeEach
    void limparBanco() {
        BANCO.executarComoAdmin("truncate aulas.penalidade_reserva, aulas.reserva, aulas.aula restart identity cascade; "
                + "truncate financeiro.bloqueio_financeiro, financeiro.pagamento, financeiro.mensalidade, "
                + "matriculas.congelamento, matriculas.matricula, comum.aluno restart identity cascade");
        relogio.ajustar(LocalDateTime.of(2026, 12, 10, 9, 0));
    }

    /** Students with an enrollment, written as Matriculas would have written them. */
    protected static void alunosMatriculados(long primeiro, long ultimo, long planoId, long unidadeBase) {
        BANCO.executarComoAdmin("""
                insert into comum.aluno (id, nome, cpf, email, nascimento, codigo_carteirinha)
                select n, 'Aluno ' || n, lpad(n::text, 11, '0'), 'a@a', '1990-01-01', lpad(n::text, 10, '0')
                from generate_series(%d, %d) n;
                insert into matriculas.matricula (aluno_id, plano_id, unidade_base_id, status, inicio, dia_vencimento)
                select n, %d, %d, 'ATIVA', '2026-11-10', 10 from generate_series(%d, %d) n;
                """.formatted(primeiro, ultimo, planoId, unidadeBase, primeiro, ultimo));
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
