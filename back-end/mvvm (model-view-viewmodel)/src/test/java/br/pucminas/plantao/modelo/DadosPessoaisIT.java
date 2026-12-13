package br.pucminas.plantao.modelo;

import br.pucminas.plantao.TesteDeIntegracao;
import br.pucminas.plantao.modelo.dados.ChegadaRegistrada;
import br.pucminas.plantao.modelo.dados.DadosChegada;
import br.pucminas.plantao.modelo.dados.HistoricoAtendimento;
import br.pucminas.plantao.modelo.dados.PacienteEncontrado;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoHistorico;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 18 on the real database, connected as the application user. */
class DadosPessoaisIT extends TesteDeIntegracao {

    @Autowired
    ServicoAtendimento atendimento;

    @Autowired
    ServicoHistorico historico;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    @DisplayName("Nome e CPF ficam cifrados no banco; a busca pelo CPF acha o paciente pelo hash")
    void cifradosNoBanco() {
        ChegadaRegistrada chegada = como("recepcao", () -> atendimento.registrarChegada(
                new DadosChegada("Maria da Silva Costa", null, LocalDate.of(1980, 5, 2), "529.982.247-25", null)));

        Map<String, Object> linha = jdbc.queryForMap(
                "SELECT p.nome_cifrado, p.cpf_cifrado, p.cpf_hash FROM paciente p "
                        + "JOIN atendimento a ON a.paciente_id = p.id WHERE a.id = ?", chegada.atendimentoId());
        assertThat(linha.values()).allSatisfy(valor ->
                assertThat(String.valueOf(valor)).doesNotContain("Maria").doesNotContain("52998224725"));

        assertThat(como("recepcao", () -> atendimento.buscarPorCpf("52998224725")))
                .map(PacienteEncontrado::nome).contains("Maria da Silva Costa");
        assertThat(chegada.senha()).isEqualTo("P12");
    }

    @Test
    @DisplayName("Seção 18: o usuário da aplicação não altera nem apaga a trilha de auditoria")
    void auditoriaSoCresce() {
        como("recepcao", () -> atendimento.registrarChegada(
                new DadosChegada("Paulo Reis", null, null, null, null)));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM evento_auditoria", Integer.class)).isPositive();

        assertThatThrownBy(() -> jdbc.update("UPDATE evento_auditoria SET acao = 'OUTRA'"))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM evento_auditoria"))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM atendimento"))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
    }

    @Test
    @DisplayName("Abrir o histórico completo fica registrado; só o coordenador abre")
    void historicoAuditado() {
        UUID p01 = atendimentosPorSenha().get("P01");

        HistoricoAtendimento visto = como("coordenador", () -> historico.historico(p01));

        assertThat(visto.nome()).isEqualTo("Ana Souza");
        List<String> acoes = jdbc.queryForList(
                "SELECT acao FROM evento_auditoria WHERE atendimento_id = ?", String.class, p01);
        assertThat(acoes).contains("CONSULTA_HISTORICO");
        assertThatThrownBy(() -> como("helena", () -> historico.historico(p01)))
                .isInstanceOf(AccessDeniedException.class);
    }
}
