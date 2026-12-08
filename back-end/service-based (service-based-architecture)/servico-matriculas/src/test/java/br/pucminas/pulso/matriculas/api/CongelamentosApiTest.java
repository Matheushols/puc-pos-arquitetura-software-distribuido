package br.pucminas.pulso.matriculas.api;

import br.pucminas.pulso.banco.ContratoDeVisao;
import br.pucminas.pulso.matriculas.IntegracaoTest;
import br.pucminas.pulso.matriculas.agendamento.CongelamentosJob;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RF03 through the API, reading financeiro.vw_aluno_em_dia, and the contract of vw_matricula_vigente. */
class CongelamentosApiTest extends IntegracaoTest {

    @Autowired
    private CongelamentosJob job;

    private long aluno;
    private long matricula;

    @BeforeEach
    void marinaMatriculada() throws Exception {
        aluno = id(mvc.perform(post("/api/v1/alunos").contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Marina Costa","cpf":"12345678901","email":"marina@exemplo.com","nascimento":"1995-04-12"}"""))
                .andReturn().getResponse().getContentAsString());
        matricula = id(mvc.perform(post("/api/v1/matriculas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alunoId\":%d,\"planoId\":2,\"unidadeBaseId\":1}".formatted(aluno)))
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Congelamento que começa hoje congela na hora; o agendador o encerra depois do último dia")
    void congelaEDescongelaPeloAgendador() throws Exception {
        congelar("2026-11-10", "2026-11-24")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dias").value(15));
        mvc.perform(get("/api/v1/matriculas/" + matricula))
                .andExpect(jsonPath("$.status").value("CONGELADA"))
                .andExpect(jsonPath("$.diasCongelados").value(15))
                .andExpect(jsonPath("$.fimFidelidade").value("2027-02-25"));

        relogio.ajustar(LocalDateTime.of(2026, 11, 25, 0, 5));
        job.executar();

        mvc.perform(get("/api/v1/matriculas/" + matricula)).andExpect(jsonPath("$.status").value("ATIVA"));
    }

    @Test
    @DisplayName("Congelamento futuro só começa no dia dele, pelo agendador")
    void congelamentoFuturo() throws Exception {
        congelar("2026-12-01", "2026-12-10").andExpect(status().isCreated());
        mvc.perform(get("/api/v1/matriculas/" + matricula)).andExpect(jsonPath("$.status").value("ATIVA"));

        relogio.ajustar(LocalDateTime.of(2026, 12, 1, 0, 5));
        job.executar();

        mvc.perform(get("/api/v1/matriculas/" + matricula))
                .andExpect(jsonPath("$.status").value("CONGELADA"))
                .andExpect(jsonPath("$.diasCongelados").value(10));
    }

    @Test
    @DisplayName("Descongelar antes devolve os dias não usados")
    void descongelarAntes() throws Exception {
        congelar("2026-11-10", "2026-11-29").andExpect(status().isCreated());
        relogio.ajustar(LocalDateTime.of(2026, 11, 15, 10, 0));

        mvc.perform(post("/api/v1/matriculas/" + matricula + "/descongelamento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATIVA"))
                .andExpect(jsonPath("$.diasCongelados").value(5));
    }

    @Test
    @DisplayName("T03 pela API: congelar 6 dias devolve 422")
    void t03PelaApi() throws Exception {
        congelar("2026-11-10", "2026-11-15")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Congelamento não permitido"));
    }

    @Test
    @DisplayName("RN04: com mensalidade atrasada no Financeiro, o congelamento é recusado (lido de vw_aluno_em_dia)")
    void naoCongelaQuemEstaEmAtraso() throws Exception {
        BANCO.executarComoAdmin("""
                insert into financeiro.mensalidade (matricula_id, aluno_id, numero, vencimento, inicio_atraso, valor, status)
                values (%d, %d, 2, '2026-12-10', '2026-12-10', 119.90, 'ATRASADA')""".formatted(matricula, aluno));

        congelar("2026-11-10", "2026-11-24")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Congelamento não permitido: há mensalidade em atraso."));
    }

    @Test
    @DisplayName("T32 (dono): vw_matricula_vigente mantém as colunas publicadas")
    void contratoDaVisao() {
        assertThat(ContratoDeVisao.violacoes(BANCO.admin(), "matriculas", "vw_matricula_vigente", Map.ofEntries(
                Map.entry("aluno_id", "bigint"), Map.entry("matricula_id", "bigint"),
                Map.entry("status", "character varying"), Map.entry("plano_id", "bigint"),
                Map.entry("abrangencia", "character varying"), Map.entry("faixa_horario", "character varying"),
                Map.entry("unidade_base_id", "bigint"), Map.entry("valor_mensal", "numeric"),
                Map.entry("inicio", "date"), Map.entry("dia_vencimento", "integer"),
                Map.entry("dias_congelados", "integer")))).isEmpty();
    }

    private org.springframework.test.web.servlet.ResultActions congelar(String inicio, String fim) throws Exception {
        return mvc.perform(post("/api/v1/matriculas/" + matricula + "/congelamentos").contentType(MediaType.APPLICATION_JSON)
                .content("{\"inicio\":\"%s\",\"fim\":\"%s\",\"motivo\":\"Viagem\"}".formatted(inicio, fim)));
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
