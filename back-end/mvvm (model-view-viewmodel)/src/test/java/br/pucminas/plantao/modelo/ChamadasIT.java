package br.pucminas.plantao.modelo;

import br.pucminas.plantao.TesteDeIntegracao;
import br.pucminas.plantao.modelo.dados.DadosTriagem;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.dados.SituacaoConsultorio;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.EstadoConsultorio;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;
import br.pucminas.plantao.modelo.entidades.StatusAtendimento;
import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import br.pucminas.plantao.modelo.repositorios.AtendimentoRepository;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import br.pucminas.plantao.modelo.servicos.ServicoConsultorios;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static br.pucminas.plantao.modelo.Exemplos.SEXTA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class ChamadasIT extends TesteDeIntegracao {

    @Autowired
    ServicoAtendimento atendimento;

    @Autowired
    ServicoChamadas chamadas;

    @Autowired
    ServicoConsultorios consultorios;

    @Autowired
    AtendimentoRepository repositorio;

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbc;

    private Map<String, UUID> ids;

    @BeforeEach
    void p01EP02NaFila() {
        ids = atendimentosPorSenha();
        triagem("19:02", "P01", Cor.AMARELO);
        triagem("19:05", "P02", Cor.VERDE);
        relogio.ajustar(SEXTA + "T19:10");
    }

    @Test
    @DisplayName("T11: dois médicos clicam em chamar próximo ao mesmo tempo: cada um recebe um paciente")
    void t11ChamadasSimultaneas() throws Exception {
        ExecutorService medicos = Executors.newFixedThreadPool(2);
        try (Connection trava = dataSource.getConnection()) {
            // Holding the first patient's row makes both calls read the same queue and meet at the same row.
            trava.setAutoCommit(false);
            try (Statement sql = trava.createStatement()) {
                sql.execute("SELECT 1 FROM atendimento WHERE id = '" + ids.get("P01") + "' FOR UPDATE");
            }

            Future<String> helena = medicos.submit(() -> como("helena", () -> chamadas.chamarProximo(C1)));
            Future<String> otavio = medicos.submit(() -> como("otavio", () -> chamadas.chamarProximo(C2)));
            await().atMost(Duration.ofSeconds(15)).until(() -> sessoesEsperandoTrava() == 2);
            trava.rollback();

            assertThat(List.of(helena.get(15, TimeUnit.SECONDS), otavio.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("P01", "P02");
        } finally {
            medicos.shutdownNow();
        }
        assertThat(consultas.consultorios()).extracting(SituacaoConsultorio::estado)
                .containsOnly(EstadoConsultorio.OCUPADO);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM chamada", Integer.class)).isEqualTo(2);
    }

    @Test
    @DisplayName("T12: três chamadas sem comparecer, a 2 minutos uma da outra: evasão e consultório livre")
    void t12Evasao() {
        como("helena", () -> chamadas.chamarProximo(C1));
        relogio.avancar(Duration.ofMinutes(1));
        assertThatThrownBy(() -> como("helena", () -> chamadas.chamarNovamente(C1)))
                .isInstanceOf(RegraNegocioException.class);
        relogio.avancar(Duration.ofMinutes(1));
        como("helena", () -> chamadas.chamarNovamente(C1));
        relogio.avancar(Duration.ofMinutes(2));
        como("helena", () -> chamadas.chamarNovamente(C1));
        relogio.avancar(Duration.ofMinutes(2));
        como("helena", () -> chamadas.registrarNaoComparecimento(C1));

        assertThat(repositorio.findById(ids.get("P01")).orElseThrow().getStatus())
                .isEqualTo(StatusAtendimento.EVASAO);
        assertThat(consultas.consultorios().getFirst().estado()).isEqualTo(EstadoConsultorio.LIVRE);
        assertThat(jdbc.queryForList("SELECT tentativa FROM chamada ORDER BY em", Integer.class))
                .containsExactly(1, 2, 3);
        assertThat(consultas.filaAtual()).extracting(ItemFila::senha).containsExactly("P02");
    }

    @Test
    @DisplayName("RN09: chamar fora da ordem exige motivo, que fica na chamada")
    void foraDaOrdem() {
        assertThatThrownBy(() -> como("helena", () -> chamadas.chamarEspecifico(C1, ids.get("P02"), " ")))
                .hasMessageContaining("motivo");

        como("helena", () -> chamadas.chamarEspecifico(C1, ids.get("P02"), "retorno de exame"));

        assertThat(jdbc.queryForObject("SELECT motivo_fora_da_ordem FROM chamada", String.class))
                .isEqualTo("retorno de exame");
    }

    @Test
    @DisplayName("RN11: com o médico deslocado para a emergência, o consultório não chama")
    void consultorioDeslocado() {
        como("coordenador", () -> consultorios.deslocar(C2));

        assertThatThrownBy(() -> como("otavio", () -> chamadas.chamarProximo(C2)))
                .hasMessageContaining("não está livre");
        assertThat(consultas.consultorios().get(1).estado()).isEqualTo(EstadoConsultorio.DESLOCADO);
    }

    @Test
    @DisplayName("Seção 15: o enfermeiro não chama paciente, nem chamando o serviço direto")
    void enfermeiroNaoChama() {
        assertThatThrownBy(() -> como("enfermeiro", () -> chamadas.chamarProximo(C1)))
                .isInstanceOf(AccessDeniedException.class);
    }

    private int sessoesEsperandoTrava() {
        return jdbc.queryForObject("""
                SELECT count(*) FROM pg_stat_activity
                WHERE datname = current_database() AND wait_event_type = 'Lock'
                """, Integer.class);
    }

    private void triagem(String hora, String senha, Cor cor) {
        relogio.ajustar(SEXTA + "T" + hora);
        como("enfermeiro", () -> atendimento.classificar(ids.get(senha),
                new DadosTriagem("queixa", SinaisVitais.nenhum(), cor)));
    }
}
