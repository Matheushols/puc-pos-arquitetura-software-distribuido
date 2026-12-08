package br.pucminas.pulso.matriculas.api;

import br.pucminas.pulso.matriculas.IntegracaoTest;
import br.pucminas.pulso.matriculas.agendamento.ReenvioCobrancaJob;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MatriculasApiTest extends IntegracaoTest {

    /** Ids of the initial catalog (migration V2). */
    static final long SAVASSI = 1;
    static final long PAMPULHA = 2;
    static final long MENSAL_UNIDADE = 1;
    static final long TRIMESTRAL_REDE = 2;

    @Autowired
    private ReenvioCobrancaJob reenvio;

    @Test
    @DisplayName("RF02: cadastra a aluna e a matricula; com a cobrança confirmada, a matrícula já nasce ATIVA")
    void matriculaAtiva() throws Exception {
        long aluno = cadastrarAluno("Marina Costa", "12345678901");

        mvc.perform(post("/api/v1/matriculas").contentType(MediaType.APPLICATION_JSON)
                        .content(matricula(aluno, TRIMESTRAL_REDE, SAVASSI)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("ATIVA"))
                .andExpect(jsonPath("$.inicio").value("2026-11-10"))
                .andExpect(jsonPath("$.diaVencimento").value(10))
                .andExpect(jsonPath("$.fimFidelidade").value("2027-02-10"));
    }

    @Test
    @DisplayName("T02: segunda matrícula ativa para o mesmo aluno devolve 409")
    void t02SegundaMatricula() throws Exception {
        long aluno = cadastrarAluno("Marina Costa", "12345678901");
        matricular(aluno, TRIMESTRAL_REDE);

        mvc.perform(post("/api/v1/matriculas").contentType(MediaType.APPLICATION_JSON)
                        .content(matricula(aluno, MENSAL_UNIDADE, PAMPULHA)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Aluno já tem matrícula ativa"));
    }

    @Test
    @DisplayName("T28 (lado do Matrículas): Financeiro fora do ar deixa a matrícula AGUARDANDO_COBRANCA até o reenvio")
    void financeiroForaDoAr() throws Exception {
        when(financeiro.gerarPrimeiraCobranca(any())).thenReturn(false);
        long aluno = cadastrarAluno("Marina Costa", "12345678901");

        String id = JsonPath.read(mvc.perform(post("/api/v1/matriculas").contentType(MediaType.APPLICATION_JSON)
                        .content(matricula(aluno, TRIMESTRAL_REDE, SAVASSI)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_COBRANCA"))
                .andReturn().getResponse().getContentAsString(), "$.id").toString();

        when(financeiro.gerarPrimeiraCobranca(any())).thenReturn(true);
        reenvio.reenviar();
        reenvio.reenviar();

        mvc.perform(get("/api/v1/matriculas/" + id)).andExpect(jsonPath("$.status").value("ATIVA"));
        verify(financeiro, times(2)).gerarPrimeiraCobranca(any());
    }

    @Test
    @DisplayName("Seção 15.5: Pedro simula o cancelamento do Trimestral logo depois da primeira paga e vê 47,96")
    void simulacaoDoPedro() throws Exception {
        long id = matricular(cadastrarAluno("Pedro Lima", "98765432100"), TRIMESTRAL_REDE);
        relogio.ajustar(LocalDateTime.of(2026, 11, 12, 10, 0));

        mvc.perform(get("/api/v1/matriculas/" + id + "/simular-cancelamento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensalidadesRestantes").value(2))
                .andExpect(jsonPath("$.valorRestante").value(239.80))
                .andExpect(jsonPath("$.multa").value(47.96));

        mvc.perform(post("/api/v1/matriculas/" + id + "/cancelamento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"))
                .andExpect(jsonPath("$.multaCancelamento").value(47.96));
    }

    @Test
    @DisplayName("Depois de cancelar, o aluno pode se matricular de novo")
    void novaMatriculaDepoisDeCancelar() throws Exception {
        long aluno = cadastrarAluno("Pedro Lima", "98765432100");
        long id = matricular(aluno, MENSAL_UNIDADE);
        mvc.perform(post("/api/v1/matriculas/" + id + "/cancelamento")).andExpect(status().isOk());

        mvc.perform(post("/api/v1/matriculas").contentType(MediaType.APPLICATION_JSON)
                        .content(matricula(aluno, TRIMESTRAL_REDE, SAVASSI)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Seção 16: CPF repetido é 409, CPF inválido é 400 e aluno inexistente é 404")
    void errosDeCadastro() throws Exception {
        cadastrarAluno("Marina Costa", "12345678901");

        mvc.perform(post("/api/v1/alunos").contentType(MediaType.APPLICATION_JSON).content(aluno("Outra", "12345678901")))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/alunos").contentType(MediaType.APPLICATION_JSON).content(aluno("Outra", "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("cpf: deve ter 11 dígitos"));
        mvc.perform(post("/api/v1/matriculas").contentType(MediaType.APPLICATION_JSON)
                        .content(matricula(999, TRIMESTRAL_REDE, SAVASSI)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("RF01: lista o catálogo inicial com os quatro planos da RN01")
    void catalogo() throws Exception {
        mvc.perform(get("/api/v1/planos"))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].nome").value("Fora do Pico"))
                .andExpect(jsonPath("$[3].faixaHorario").value("FORA_DO_PICO"));
        mvc.perform(get("/api/v1/unidades")).andExpect(jsonPath("$[0].nome").value("Savassi"));
    }

    private long cadastrarAluno(String nome, String cpf) throws Exception {
        String resposta = mvc.perform(post("/api/v1/alunos").contentType(MediaType.APPLICATION_JSON).content(aluno(nome, cpf)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoCarteirinha").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private long matricular(long aluno, long plano) throws Exception {
        String resposta = mvc.perform(post("/api/v1/matriculas").contentType(MediaType.APPLICATION_JSON)
                        .content(matricula(aluno, plano, SAVASSI)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private static String aluno(String nome, String cpf) {
        return """
                {"nome":"%s","cpf":"%s","email":"aluno@exemplo.com","telefone":"31999990000","nascimento":"1995-04-12"}
                """.formatted(nome, cpf);
    }

    private static String matricula(long aluno, long plano, long unidade) {
        return """
                {"alunoId":%d,"planoId":%d,"unidadeBaseId":%d}""".formatted(aluno, plano, unidade);
    }
}
