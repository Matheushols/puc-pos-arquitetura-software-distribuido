package br.pucminas.pulso.acesso;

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

/** The service against the shared database, connected as svc_acesso. Other schemas are arranged as admin. */
@SpringBootTest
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
        registro.add("spring.datasource.username", Servico.ACESSO::usuario);
        registro.add("spring.datasource.password", Servico.ACESSO::senha);
    }

    @BeforeEach
    void limparBanco() {
        BANCO.executarComoAdmin("truncate acesso.passagem, financeiro.bloqueio_financeiro, financeiro.pagamento, "
                + "financeiro.mensalidade, matriculas.congelamento, matriculas.matricula, comum.aluno restart identity cascade");
        relogio.ajustar(LocalDateTime.of(2026, 12, 16, 7, 10));
    }

    /** A student with an enrollment, written as Matriculas would have written it. */
    protected static void alunoMatriculado(long alunoId, String nome, String carteirinha, long planoId, long unidadeBase,
                                           String status) {
        BANCO.executarComoAdmin("""
                insert into comum.aluno (id, nome, cpf, email, nascimento, codigo_carteirinha)
                values (%d, '%s', lpad('%d', 11, '0'), 'a@a', '1990-01-01', '%s');
                insert into matriculas.matricula (aluno_id, plano_id, unidade_base_id, status, inicio, dia_vencimento)
                values (%d, %d, %d, '%s', '2026-11-10', 10);
                """.formatted(alunoId, nome, alunoId, carteirinha, alunoId, planoId, unidadeBase, status));
    }

    /** A late fee in Financeiro's schema, and optionally the block of RN19. */
    protected static void mensalidadeAtrasada(long alunoId, boolean bloqueado) {
        BANCO.executarComoAdmin("""
                insert into financeiro.mensalidade (id, matricula_id, aluno_id, numero, vencimento, inicio_atraso, valor, status)
                values (3087, 1, %d, 2, '2026-12-10', '2026-12-10', 119.90, 'ATRASADA');
                """.formatted(alunoId));
        if (bloqueado) {
            BANCO.executarComoAdmin("""
                    insert into financeiro.bloqueio_financeiro (aluno_id, inicio, mensalidade_id)
                    values (%d, '2026-12-16 00:10:00-03', 3087)""".formatted(alunoId));
        }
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
