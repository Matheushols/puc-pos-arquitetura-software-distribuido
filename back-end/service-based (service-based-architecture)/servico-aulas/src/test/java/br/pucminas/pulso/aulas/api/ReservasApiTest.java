package br.pucminas.pulso.aulas.api;

import br.pucminas.pulso.aulas.IntegracaoTest;
import br.pucminas.pulso.aulas.agendamento.FechamentoAulasJob;
import br.pucminas.pulso.aulas.dominio.Reserva;
import br.pucminas.pulso.aulas.dominio.StatusReserva;
import br.pucminas.pulso.aulas.negocio.ServicoReserva;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReservasApiTest extends IntegracaoTest {

    private static final long SPINNING = 1;
    private static final long SAVASSI = 1;
    private static final long PAMPULHA = 2;
    private static final long MENSAL_UNIDADE = 1;
    private static final long TRIMESTRAL_REDE = 2;
    private static final long FORA_DO_PICO = 4;
    private static final String SABADO_9H = "2026-12-12T09:00:00-03:00";

    @Autowired
    private FechamentoAulasJob fechamento;
    @Autowired
    private ServicoReserva servicoReserva;

    @Test
    @DisplayName("Seção 15.2: a aula de spinning lota, João e Ana entram na fila e são promovidos pelos cancelamentos")
    void secao152() throws Exception {
        alunosMatriculados(1, 20, TRIMESTRAL_REDE, SAVASSI);
        alunosMatriculados(201, 202, TRIMESTRAL_REDE, SAVASSI);
        long aula = criarAula(SAVASSI, SABADO_9H, 20);

        List<Long> confirmadas = new java.util.ArrayList<>();
        for (long aluno = 1; aluno <= 20; aluno++) {
            confirmadas.add(id(reservar(aula, aluno).andExpect(jsonPath("$.status").value("CONFIRMADA"))));
        }
        relogio.ajustar(LocalDateTime.of(2026, 12, 10, 9, 5));
        long joao = id(reservar(aula, 201).andExpect(jsonPath("$.status").value("EM_FILA"))
                .andExpect(jsonPath("$.posicaoFila").value(1)));
        relogio.ajustar(LocalDateTime.of(2026, 12, 10, 9, 12));
        long ana = id(reservar(aula, 202).andExpect(jsonPath("$.posicaoFila").value(2)));

        relogio.ajustar(LocalDateTime.of(2026, 12, 11, 20, 0));
        mvc.perform(delete("/api/v1/reservas/" + confirmadas.get(0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contouFalta").value(false))
                .andExpect(jsonPath("$.promovida.id").value(joao));
        mvc.perform(get("/api/v1/reservas/" + ana)).andExpect(jsonPath("$.posicaoFila").value(1));

        relogio.ajustar(LocalDateTime.of(2026, 12, 12, 8, 20));
        mvc.perform(delete("/api/v1/reservas/" + confirmadas.get(1)))
                .andExpect(jsonPath("$.reserva.status").value("CANCELADA_TARDE"))
                .andExpect(jsonPath("$.contouFalta").value(true))
                .andExpect(jsonPath("$.promovida.id").value(ana));

        mvc.perform(get("/api/v1/aulas").param("unidadeId", "1").param("data", "2026-12-12"))
                .andExpect(jsonPath("$[0].vagas").value(0))
                .andExpect(jsonPath("$[0].fila").value(0));
    }

    @Test
    @DisplayName("T08: reservar 49 h antes devolve 422")
    void t08ForaDaJanela() throws Exception {
        alunosMatriculados(1, 1, TRIMESTRAL_REDE, SAVASSI);
        long aula = criarAula(SAVASSI, SABADO_9H, 20);
        relogio.ajustar(LocalDateTime.of(2026, 12, 10, 8, 0));

        reservar(aula, 1)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Reserva não permitida"));
    }

    @Test
    @DisplayName("RN07: plano de unidade não reserva em outra, e fora do pico não reserva sábado")
    void regrasDoPlano() throws Exception {
        alunosMatriculados(1, 1, MENSAL_UNIDADE, SAVASSI);
        alunosMatriculados(2, 2, FORA_DO_PICO, SAVASSI);
        long naPampulha = criarAula(PAMPULHA, SABADO_9H, 20);
        long naSavassi = criarAula(SAVASSI, SABADO_9H, 20);

        reservar(naPampulha, 1).andExpect(jsonPath("$.detail").value("Reserva não permitida: o plano só vale na unidade de origem."));
        reservar(naSavassi, 2).andExpect(jsonPath("$.detail").value("Reserva não permitida: a aula começa fora do horário do plano."));
    }

    @Test
    @DisplayName("RN07: aluno com bloqueio financeiro tem as reservas suspensas (lido de vw_bloqueio)")
    void bloqueadoNaoReserva() throws Exception {
        alunosMatriculados(1, 1, TRIMESTRAL_REDE, SAVASSI);
        BANCO.executarComoAdmin("""
                insert into financeiro.mensalidade (id, matricula_id, aluno_id, numero, vencimento, inicio_atraso, valor, status)
                values (1, 1, 1, 2, '2026-12-01', '2026-12-01', 119.90, 'ATRASADA');
                insert into financeiro.bloqueio_financeiro (aluno_id, inicio, mensalidade_id) values (1, now(), 1)""");
        long aula = criarAula(SAVASSI, SABADO_9H, 20);

        reservar(aula, 1).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Reservas suspensas"));
    }

    @Test
    @DisplayName("T14: 3 faltas em 30 dias bloqueiam novas reservas por 7 dias")
    void t14TresFaltas() throws Exception {
        alunosMatriculados(1, 1, TRIMESTRAL_REDE, SAVASSI);
        for (int dia = 1; dia <= 3; dia++) {
            relogio.ajustar(LocalDateTime.of(2026, 12, dia, 7, 0));
            long aula = criarAula(SAVASSI, "2026-12-0%dT09:00:00-03:00".formatted(dia), 20);
            reservar(aula, 1).andExpect(status().isCreated());
            relogio.ajustar(LocalDateTime.of(2026, 12, dia, 10, 0));
            fechamento.executar();
        }
        long proxima = criarAula(SAVASSI, "2026-12-04T09:00:00-03:00", 20);

        relogio.ajustar(LocalDateTime.of(2026, 12, 3, 12, 0));
        reservar(proxima, 1).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Reservas suspensas por faltas até 10/12 09:45."));
    }

    @Test
    @DisplayName("Seção 16: dois alunos disputando a última vaga: um confirma e o outro vai para a fila, sem erro")
    void disputaPelaUltimaVaga() throws Exception {
        alunosMatriculados(1, 2, TRIMESTRAL_REDE, SAVASSI);
        long aula = criarAula(SAVASSI, SABADO_9H, 1);
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Reserva> primeiro = executor.submit(disputar(largada, aula, 1L));
            Future<Reserva> segundo = executor.submit(disputar(largada, aula, 2L));
            largada.countDown();
            assertThat(List.of(primeiro.get().getStatus(), segundo.get().getStatus()))
                    .containsExactlyInAnyOrder(StatusReserva.CONFIRMADA, StatusReserva.EM_FILA);
        } finally {
            executor.shutdown();
        }
        mvc.perform(get("/api/v1/aulas/" + aula)).andExpect(jsonPath("$.vagas").value(0)).andExpect(jsonPath("$.fila").value(1));
    }

    private Callable<Reserva> disputar(CountDownLatch largada, long aula, long aluno) {
        return () -> {
            largada.await();
            return servicoReserva.reservar(aula, aluno);
        };
    }

    @Test
    @DisplayName("RF09: check-in na aula; quem não fez vira falta quando a aula termina e a fila expira no início")
    void presencaEFechamento() throws Exception {
        alunosMatriculados(1, 3, TRIMESTRAL_REDE, SAVASSI);
        long aula = criarAula(SAVASSI, SABADO_9H, 2);
        long presente = id(reservar(aula, 1));
        long ausente = id(reservar(aula, 2));
        long naFila = id(reservar(aula, 3));

        relogio.ajustar(LocalDateTime.of(2026, 12, 12, 8, 40));
        mvc.perform(post("/api/v1/reservas/" + presente + "/presenca")).andExpect(jsonPath("$.status").value("PRESENTE"));
        relogio.ajustar(LocalDateTime.of(2026, 12, 12, 9, 50));
        fechamento.executar();

        mvc.perform(get("/api/v1/reservas/" + ausente)).andExpect(jsonPath("$.status").value("FALTA"));
        mvc.perform(get("/api/v1/reservas/" + naFila)).andExpect(jsonPath("$.status").value("EXPIRADA"));
        mvc.perform(get("/api/v1/aulas/" + aula)).andExpect(jsonPath("$.status").value("ENCERRADA"));
    }

    @Test
    @DisplayName("RN08: um aluno só tem uma reserva por aula, mas pode voltar depois de cancelar sem falta")
    void umaReservaPorAula() throws Exception {
        alunosMatriculados(1, 1, TRIMESTRAL_REDE, SAVASSI);
        long aula = criarAula(SAVASSI, SABADO_9H, 20);
        long reserva = id(reservar(aula, 1));

        reservar(aula, 1).andExpect(status().isConflict());
        mvc.perform(delete("/api/v1/reservas/" + reserva)).andExpect(status().isOk());
        reservar(aula, 1).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(reserva));
    }

    private long criarAula(long unidade, String inicio, int capacidade) throws Exception {
        return id(mvc.perform(post("/api/v1/aulas").contentType(MediaType.APPLICATION_JSON).content("""
                        {"modalidadeId":%d,"unidadeId":%d,"professor":"Carla","inicio":"%s","capacidade":%d}"""
                        .formatted(SPINNING, unidade, inicio, capacidade)))
                .andExpect(status().isCreated()));
    }

    private ResultActions reservar(long aula, long aluno) throws Exception {
        return mvc.perform(post("/api/v1/aulas/" + aula + "/reservas").contentType(MediaType.APPLICATION_JSON)
                .content("{\"alunoId\":%d}".formatted(aluno)));
    }

    private static long id(ResultActions resposta) throws Exception {
        return ((Number) JsonPath.read(resposta.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }
}
