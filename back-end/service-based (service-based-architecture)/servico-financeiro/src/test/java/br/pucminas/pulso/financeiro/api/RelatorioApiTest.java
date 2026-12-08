package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.IntegracaoTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RF15, section 15.6: one query across comum, financeiro and acesso, read as svc_financeiro. */
class RelatorioApiTest extends IntegracaoTest {

    @Test
    @DisplayName("Lista quem está bloqueado e entrou durante a tolerância, contando só as passagens liberadas")
    void inadimplentesFrequentes() throws Exception {
        BANCO.executarComoAdmin("truncate acesso.passagem restart identity");
        matriculaNoEsquemaDoMatriculas(1042, 1, 2, "2026-11-10", "ATIVA");
        matriculaNoEsquemaDoMatriculas(7, 2, 1, "2026-11-10", "ATIVA");
        matriculaNoEsquemaDoMatriculas(8, 3, 2, "2026-11-10", "ATIVA");
        BANCO.executarComoAdmin("""
                insert into financeiro.mensalidade (id, matricula_id, aluno_id, numero, vencimento, inicio_atraso, valor, status)
                values (10, 1, 1042, 2, '2026-12-10', '2026-12-10', 119.90, 'ATRASADA'),
                       (11, 2, 7, 2, '2026-12-10', '2026-12-10', 129.90, 'ATRASADA'),
                       (12, 3, 8, 2, '2026-12-10', '2026-12-10', 119.90, 'PAGA');
                insert into financeiro.bloqueio_financeiro (aluno_id, inicio, mensalidade_id)
                values (1042, '2026-12-16 00:10-03', 10), (7, '2026-12-16 00:10-03', 11);
                insert into acesso.passagem (catraca_id, aluno_id, ocorrida_em, decisao, motivo, modo) values
                    (1, 1042, '2026-12-14 07:00-03', 'LIBERADA', null, 'ONLINE'),
                    (2, 1042, '2026-12-15 07:05-03', 'LIBERADA', null, 'ONLINE'),
                    (2, 1042, '2026-12-16 07:10-03', 'NEGADA', 'INADIMPLENCIA', 'ONLINE'),
                    (1, 8, '2026-12-15 08:00-03', 'LIBERADA', null, 'ONLINE');
                """);

        mvc.perform(get("/api/v1/relatorios/inadimplentes-frequentes").param("de", "2026-12-01").param("ate", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].alunoId").value(1042))
                .andExpect(jsonPath("$[0].passagensLiberadas").value(2));
    }

    @Test
    @DisplayName("Período invertido é 400")
    void periodoInvertido() throws Exception {
        mvc.perform(get("/api/v1/relatorios/inadimplentes-frequentes").param("de", "2026-12-31").param("ate", "2026-12-01"))
                .andExpect(status().isBadRequest());
    }
}
