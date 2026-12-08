package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.banco.ContratoDeVisao;
import br.pucminas.pulso.banco.Servico;
import br.pucminas.pulso.financeiro.IntegracaoTest;
import br.pucminas.pulso.financeiro.agendamento.CobrancaJob;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.persistencia.MensalidadeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 18.1: the views Financeiro publishes keep their columns, and they say what the readers expect. */
class VisoesPublicadasTest extends IntegracaoTest {

    @Autowired
    private MensalidadeRepository mensalidades;
    @Autowired
    private CobrancaJob job;

    @Test
    @DisplayName("Contrato de vw_bloqueio e vw_aluno_em_dia")
    void contratos() {
        assertThat(ContratoDeVisao.violacoes(BANCO.admin(), "financeiro", "vw_bloqueio", Map.of(
                "aluno_id", "bigint", "bloqueado", "boolean", "desde", "timestamp with time zone"))).isEmpty();
        assertThat(ContratoDeVisao.violacoes(BANCO.admin(), "financeiro", "vw_aluno_em_dia", Map.of(
                "aluno_id", "bigint", "em_dia", "boolean"))).isEmpty();
    }

    @Test
    @DisplayName("Os leitores veem o atraso no 1º dia e o bloqueio no 6º, pela visão, sem chamar o Financeiro")
    void leitoresVeemAtrasoEBloqueio() {
        mensalidades.save(Mensalidade.aberta(7L, 1042L, 2, LocalDate.of(2026, 12, 10), new BigDecimal("119.90")));
        JdbcTemplate acesso = new JdbcTemplate(BANCO.como(Servico.ACESSO));

        rodarJobEm(LocalDate.of(2026, 12, 11));
        assertThat(acesso.queryForObject("select em_dia from financeiro.vw_aluno_em_dia where aluno_id = 1042",
                Boolean.class)).isFalse();
        assertThat(acesso.queryForObject("select bloqueado from financeiro.vw_bloqueio where aluno_id = 1042",
                Boolean.class)).isFalse();

        rodarJobEm(LocalDate.of(2026, 12, 16));
        assertThat(acesso.queryForObject("select bloqueado from financeiro.vw_bloqueio where aluno_id = 1042",
                Boolean.class)).isTrue();
    }

    private void rodarJobEm(LocalDate dia) {
        relogio.ajustar(dia.atTime(0, 10));
        job.executar();
    }
}
