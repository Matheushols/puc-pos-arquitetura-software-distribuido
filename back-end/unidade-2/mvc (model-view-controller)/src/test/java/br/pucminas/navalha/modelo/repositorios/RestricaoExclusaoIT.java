package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.TesteDeIntegracao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 8.4 straight on the database: the rule holds even for code that skips the model. */
class RestricaoExclusaoIT extends TesteDeIntegracao {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("T08: dois INSERT no mesmo intervalo do mesmo profissional, o segundo é recusado")
    void sobreposicaoRecusada() {
        inserir(1, "2026-12-23 10:00-03", "2026-12-23 10:30-03", "CONFIRMADO");

        assertThatThrownBy(() -> inserir(1, "2026-12-23 10:20-03", "2026-12-23 10:50-03", "AGUARDANDO_SINAL"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("agendamento_sem_sobreposicao");
    }

    @Test
    @DisplayName("T09: 10:00-10:30 e 10:30-11:00 não se sobrepõem")
    void intervalosEncostados() {
        inserir(1, "2026-12-23 10:00-03", "2026-12-23 10:30-03", "CONFIRMADO");
        inserir(1, "2026-12-23 10:30-03", "2026-12-23 11:00-03", "CONFIRMADO");

        assertThat(contarNoDia23()).isEqualTo(2);
    }

    @Test
    @DisplayName("Seção 8.4: cancelado, expirado, concluído ou falta não ocupam horário; outro profissional também não")
    void soAtivosOcupam() {
        for (String status : new String[] {"CANCELADO", "EXPIRADO", "CONCLUIDO", "FALTA"}) {
            inserir(1, "2026-12-23 10:00-03", "2026-12-23 10:30-03", status);
        }
        inserir(1, "2026-12-23 10:00-03", "2026-12-23 10:30-03", "CONFIRMADO");
        inserir(2, "2026-12-23 10:00-03", "2026-12-23 10:30-03", "CONFIRMADO");

        assertThat(contarNoDia23()).isEqualTo(6);
    }

    private void inserir(long profissional, String inicio, String fim, String status) {
        jdbc.update("""
                INSERT INTO agendamento (profissional_id, servico_id, cliente_id, inicio, fim, preco, status,
                                         token_cancelamento, criado_em)
                VALUES (?, 1, 1, ?::timestamptz, ?::timestamptz, 50.00, ?, md5(random()::text), TIMESTAMPTZ '2026-12-19 08:00-03')""",
                profissional, inicio, fim, status);
    }

    private int contarNoDia23() {
        return jdbc.queryForObject("""
                SELECT count(*) FROM agendamento
                WHERE inicio >= TIMESTAMPTZ '2026-12-23 00:00-03' AND inicio < TIMESTAMPTZ '2026-12-24 00:00-03'""",
                Integer.class);
    }
}
