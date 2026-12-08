package br.pucminas.pulso.pontaaponta;

import br.pucminas.pulso.matriculas.agendamento.ReenvioCobrancaJob;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static br.pucminas.pulso.banco.Servico.FINANCEIRO;
import static br.pucminas.pulso.banco.Servico.MATRICULAS;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 16: the only synchronous call between services, with the callee down. */
class ResilienciaTest {

    private Pulso pulso;

    @BeforeEach
    void subir() {
        pulso = Pulso.subir();
        pulso.relogio.ajustar(LocalDateTime.of(2026, 11, 10, 9, 0));
    }

    @AfterEach
    void descer() {
        pulso.close();
    }

    @Test
    @DisplayName("T28: Financeiro fora do ar ao matricular: AGUARDANDO_COBRANCA, ativada quando ele volta, uma única cobrança")
    void t28FinanceiroForaDoAr() {
        long aluno = pulso.post(MATRICULAS, "/api/v1/alunos", """
                {"nome":"Marina Costa","cpf":"52998224725","email":"m@exemplo.com","telefone":"31999990000","nascimento":"1995-04-12"}""")
                .id();
        pulso.desligar(FINANCEIRO);

        Resposta matricula = pulso.post(MATRICULAS, "/api/v1/matriculas", """
                {"alunoId":%d,"planoId":2,"unidadeBaseId":1}""".formatted(aluno));
        assertThat(matricula.status()).isEqualTo(201);
        assertThat(matricula.texto("status")).isEqualTo("AGUARDANDO_COBRANCA");

        ReenvioCobrancaJob reenvio = pulso.bean(MATRICULAS, ReenvioCobrancaJob.class);
        reenvio.reenviar();
        assertThat(pulso.get(MATRICULAS, "/api/v1/matriculas/" + matricula.id()).texto("status"))
                .isEqualTo("AGUARDANDO_COBRANCA");

        pulso.ligar(FINANCEIRO);
        reenvio.reenviar();
        reenvio.reenviar();

        assertThat(pulso.get(MATRICULAS, "/api/v1/matriculas/" + matricula.id()).texto("status")).isEqualTo("ATIVA");
        assertThat(pulso.get(FINANCEIRO, "/api/v1/mensalidades?alunoId=" + aluno).corpo()).hasSize(1);
    }
}
