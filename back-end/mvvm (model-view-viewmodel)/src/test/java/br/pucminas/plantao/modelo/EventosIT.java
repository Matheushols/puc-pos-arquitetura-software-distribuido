package br.pucminas.plantao.modelo;

import br.pucminas.plantao.TesteDeIntegracao;
import br.pucminas.plantao.modelo.dados.DadosTriagem;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.eventos.Inscricao;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/** Section 9.3: events leave the model only after the commit. */
class EventosIT extends TesteDeIntegracao {

    @Autowired
    ServicoAtendimento atendimento;

    @Autowired
    BarramentoEventos barramento;

    private final List<EventoFila> recebidos = new CopyOnWriteArrayList<>();
    private Inscricao inscricao;
    private Map<String, UUID> ids;

    @BeforeEach
    void ouvirOBarramento() {
        inscricao = barramento.assinar(recebidos::add);
        ids = atendimentosPorSenha();
    }

    @AfterEach
    void pararDeOuvir() {
        inscricao.cancelar();
    }

    @Test
    @DisplayName("Triagem confirmada: PacienteClassificado chega aos ouvintes")
    void triagemPublica() {
        como("enfermeiro", () -> atendimento.classificar(ids.get("P01"),
                new DadosTriagem("febre", SinaisVitais.nenhum(), Cor.AMARELO)));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(recebidos)
                .containsExactly(new EventoFila.PacienteClassificado(ids.get("P01"))));
    }

    @Test
    @DisplayName("T16: transação que falha não publica evento (a tela não mostra o que não aconteceu)")
    void t16RollbackNaoPublica() throws InterruptedException {
        como("enfermeiro", () -> atendimento.classificar(ids.get("P01"),
                new DadosTriagem("febre", SinaisVitais.nenhum(), Cor.AMARELO)));
        await().atMost(Duration.ofSeconds(5)).until(() -> recebidos.size() == 1);
        recebidos.clear();

        // The entity accepts it, the database refuses it at commit (varchar(300)): the event was already queued.
        assertThatThrownBy(() -> como("enfermeiro", () -> atendimento.reclassificar(ids.get("P01"), Cor.LARANJA,
                "x".repeat(600))))
                .isInstanceOf(RuntimeException.class);

        Thread.sleep(300);
        assertThat(recebidos).isEmpty();
        assertThat(consultas.filaAtual().getFirst().cor()).isEqualTo(Cor.AMARELO);
    }
}
