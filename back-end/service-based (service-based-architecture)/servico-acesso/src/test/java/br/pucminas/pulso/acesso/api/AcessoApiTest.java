package br.pucminas.pulso.acesso.api;

import br.pucminas.pulso.acesso.IntegracaoTest;
import br.pucminas.pulso.banco.ContratoDeVisao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AcessoApiTest extends IntegracaoTest {

    private static final long TRIMESTRAL_REDE = 2;
    private static final long MENSAL_UNIDADE = 1;
    private static final long SAVASSI = 1;
    private static final String MARINA = "0000001042";

    @Test
    @DisplayName("Seção 15.3: quarta, 16/12, 7h10, Marina bloqueada na catraca da Pampulha recebe exatamente a resposta do documento")
    void secao153CatracaNega() throws Exception {
        alunoMatriculado(1042, "Marina Costa", MARINA, TRIMESTRAL_REDE, SAVASSI, "ATIVA");
        mensalidadeAtrasada(1042, true);

        verificar(MARINA, "PAM-01")
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"liberar":false,"motivo":"INADIMPLENCIA","mensagemVisor":"Procure a recepção",
                         "aluno":{"id":1042,"primeiroNome":"Marina"},"modo":"ONLINE"}""", true));
    }

    @Test
    @DisplayName("T19 integrado: na véspera (5º dia), a catraca libera e avisa a recepção")
    void t19VesperaLiberaComAviso() throws Exception {
        relogio.ajustar(LocalDateTime.of(2026, 12, 15, 7, 10));
        alunoMatriculado(1042, "Marina Costa", MARINA, TRIMESTRAL_REDE, SAVASSI, "ATIVA");
        mensalidadeAtrasada(1042, false);

        verificar(MARINA, "PAM-01")
                .andExpect(jsonPath("$.liberar").value(true))
                .andExpect(jsonPath("$.aviso").value("MENSALIDADE_EM_ATRASO"))
                .andExpect(jsonPath("$.mensagemVisor").value("Bom treino, Marina!"));
    }

    @Test
    @DisplayName("T15 integrado: plano Unidade (Savassi) na Pampulha é negado")
    void t15Integrado() throws Exception {
        alunoMatriculado(7, "João Souza", "0000000007", MENSAL_UNIDADE, SAVASSI, "ATIVA");

        verificar("0000000007", "PAM-01").andExpect(jsonPath("$.motivo").value("UNIDADE_NAO_PERMITIDA"));
        verificar("0000000007", "SAV-01").andExpect(jsonPath("$.liberar").value(true));
    }

    @Test
    @DisplayName("T18 integrado: matrícula congelada é negada")
    void t18Integrado() throws Exception {
        alunoMatriculado(8, "Ana Lima", "0000000008", TRIMESTRAL_REDE, SAVASSI, "CONGELADA");

        verificar("0000000008", "SAV-01").andExpect(jsonPath("$.motivo").value("MATRICULA_CONGELADA"));
    }

    @Test
    @DisplayName("T21 integrado e RN15: a segunda passagem em 1 minuto é negada e as duas tentativas ficam registradas")
    void t21IntegradoERegistro() throws Exception {
        alunoMatriculado(1042, "Marina Costa", MARINA, TRIMESTRAL_REDE, SAVASSI, "ATIVA");

        verificar(MARINA, "SAV-01").andExpect(jsonPath("$.liberar").value(true));
        relogio.ajustar(LocalDateTime.of(2026, 12, 16, 7, 11));
        verificar(MARINA, "SAV-01").andExpect(jsonPath("$.motivo").value("PASSAGEM_DUPLA"));

        JdbcTemplate admin = new JdbcTemplate(BANCO.admin());
        assertThat(admin.queryForList("select concat_ws('/', decisao, motivo, modo) from acesso.passagem order by id",
                String.class)).containsExactly("LIBERADA/ONLINE", "NEGADA/PASSAGEM_DUPLA/ONLINE");
    }

    @Test
    @DisplayName("Carteirinha desconhecida é negada e a tentativa fica registrada sem aluno")
    void carteirinhaDesconhecida() throws Exception {
        verificar("9999999999", "SAV-01")
                .andExpect(jsonPath("$.motivo").value("CARTEIRINHA_DESCONHECIDA"))
                .andExpect(jsonPath("$.aluno").doesNotExist());

        assertThat(new JdbcTemplate(BANCO.admin()).queryForObject(
                "select count(*) from acesso.passagem where aluno_id is null", Integer.class)).isEqualTo(1);
    }

    @Test
    @DisplayName("Seção 17: a chave da catraca da Savassi não consulta como Pampulha")
    void chaveDeOutraCatraca() throws Exception {
        mvc.perform(post("/api/v1/acesso/verificacoes").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Pulso-Catraca", "SAV-01")
                        .content("{\"carteirinha\":\"%s\",\"catraca\":\"PAM-01\"}".formatted(MARINA)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RF11: a lista local traz só quem pode entrar na unidade, sem dados pessoais, e marca o download")
    void listaLocal() throws Exception {
        alunoMatriculado(1042, "Marina Costa", MARINA, TRIMESTRAL_REDE, SAVASSI, "ATIVA");
        alunoMatriculado(7, "João Souza", "0000000007", MENSAL_UNIDADE, SAVASSI, "ATIVA");
        alunoMatriculado(8, "Ana Lima", "0000000008", TRIMESTRAL_REDE, SAVASSI, "CONGELADA");

        mvc.perform(get("/api/v1/acesso/catracas/PAM-01/lista-local"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alunos.length()").value(1))
                .andExpect(jsonPath("$.alunos[0].primeiroNome").value("Marina"))
                .andExpect(jsonPath("$.alunos[0].carteirinha").value(MARINA))
                .andExpect(content().string(not(containsString("cpf"))));

        assertThat(new JdbcTemplate(BANCO.admin()).queryForObject(
                "select ultima_lista_em is not null from acesso.catraca where identificador = 'PAM-01'", Boolean.class))
                .isTrue();
    }

    @Test
    @DisplayName("RF11: passagens offline são aceitas com 202, gravadas como LISTA_LOCAL e não duplicam no reenvio")
    void passagensOffline() throws Exception {
        alunoMatriculado(1042, "Marina Costa", MARINA, TRIMESTRAL_REDE, SAVASSI, "ATIVA");
        String lote = """
                [{"carteirinha":"%s","ocorridaEm":"2026-12-16T09:58:00Z","liberada":true}]""".formatted(MARINA);

        for (int envio = 0; envio < 2; envio++) {
            mvc.perform(post("/api/v1/acesso/catracas/SAV-01/passagens-offline")
                            .contentType(MediaType.APPLICATION_JSON).content(lote))
                    .andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.novas").value(envio == 0 ? 1 : 0));
        }

        assertThat(new JdbcTemplate(BANCO.admin()).queryForList(
                "select aluno_id, modo from acesso.passagem"))
                .containsExactly(Map.of("aluno_id", 1042L, "modo", "LISTA_LOCAL"));
    }

    @Test
    @DisplayName("T32 (dono): as visões do Acesso mantêm as colunas publicadas")
    void contratosDasVisoes() {
        assertThat(ContratoDeVisao.violacoes(BANCO.admin(), "acesso", "vw_passagens_liberadas", Map.of(
                "aluno_id", "bigint", "unidade_id", "bigint", "ocorrida_em", "timestamp with time zone"))).isEmpty();
        assertThat(ContratoDeVisao.violacoes(BANCO.admin(), "acesso", "vw_situacao_acesso", Map.of(
                "aluno_id", "bigint", "primeiro_nome", "text", "status_matricula", "character varying",
                "abrangencia", "character varying", "faixa_horario", "character varying",
                "unidades_permitidas", "ARRAY", "bloqueado_financeiro", "boolean"))).isEmpty();
    }

    private ResultActions verificar(String carteirinha, String catraca) throws Exception {
        return mvc.perform(post("/api/v1/acesso/verificacoes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"carteirinha\":\"%s\",\"catraca\":\"%s\"}".formatted(carteirinha, catraca)));
    }
}
