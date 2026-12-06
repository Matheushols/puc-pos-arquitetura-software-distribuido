package br.pucminas.lastro;

import br.pucminas.lastro.aplicacao.ImportacaoService;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.dominio.StatusImportacao;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ContatoRepository;
import br.pucminas.lastro.persistencia.ImportacaoRepository;
import br.pucminas.lastro.persistencia.LancamentoRepository;
import br.pucminas.lastro.persistencia.RegraCategorizacaoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import br.pucminas.lastro.pipeline.filtros.Extratos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RF09 to RF14 on top of the outcome of section 14. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConciliacaoManualIntegracaoTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ImportacaoService importacoes;
    @Autowired
    ImportacaoRepository importacaoRepository;
    @Autowired
    ContaBancariaRepository contas;
    @Autowired
    ContatoRepository contatos;
    @Autowired
    TituloRepository titulos;
    @Autowired
    RegraCategorizacaoRepository regras;
    @Autowired
    LancamentoRepository lancamentos;

    private CenarioSecao14 cenario;
    private Map<String, Long> porFitid;

    @BeforeEach
    void importarOExtratoDaSecao14() throws InterruptedException {
        BancoDeTeste.limpar(jdbc);
        cenario = new CenarioSecao14(contas, contatos, titulos, regras);
        Importacao importacao = importacoes.receber(cenario.conta.getId(), "extrato.ofx",
                Extratos.ler(Extratos.SECAO_14));
        aguardarFim(importacao.getId());
        porFitid = lancamentos.findAll().stream().collect(Collectors.toMap(Lancamento::getFitid, Lancamento::getId));
    }

    @Test
    void confirmaASugestaoDoL5() throws Exception { // section 14.5, RF10
        long l5 = porFitid.get("202611110002");

        mvc.perform(get("/api/v1/lancamentos/{id}", l5))
                .andExpect(jsonPath("$.status").value("SUGESTAO"))
                .andExpect(jsonPath("$.sugestoes", hasSize(1)))
                .andExpect(jsonPath("$.sugestoes[0].pontuacao").value(66))
                .andExpect(jsonPath("$.sugestoes[0].titulo.contato").value("Empório Sabor"));

        conciliar(l5, cenario.r3.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCILIADO"))
                .andExpect(jsonPath("$.origem").value("MANUAL"))
                .andExpect(jsonPath("$.pontuacao").value(66))
                .andExpect(jsonPath("$.titulo.id").value(cenario.r3.getId()))
                .andExpect(jsonPath("$.titulo.contato").value("Empório Sabor"))
                .andExpect(jsonPath("$.titulo.status").value("BAIXADO"))
                .andExpect(jsonPath("$.titulo.dataPagamento").value("2026-11-11"))
                .andExpect(jsonPath("$.categoria").value("Receita de vendas"))
                .andExpect(jsonPath("$.sugestoes", hasSize(0)));
    }

    @Test
    void desfazerAConciliacaoDoL1ReabreOR1() throws Exception { // T25, RF13
        long l1 = porFitid.get("202611090001");

        acao(l1, "desfazer")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.origem").doesNotExist())
                .andExpect(jsonPath("$.titulo").doesNotExist());
        mvc.perform(get("/api/v1/titulos?status=ABERTO"))
                .andExpect(jsonPath("$[?(@.id == %d)].dataPagamento".formatted(cenario.r1.getId()))
                        .value(contains(nullValue())));

        acao(l1, "desfazer").andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Operação inválida para o status atual"));
        conciliar(l1, cenario.r1.getId()).andExpect(status().isOk()); // RF11: links the pending entry again
    }

    @Test
    void pagamentoParcialNaoConciliaEPodeSerRegistradoComCategoria() throws Exception { // L7, RF11, RF12
        long l7 = porFitid.get("202611130001");

        conciliar(l7, cenario.r4.getId())
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Título incompatível com o lançamento"));
        conciliar(l7, cenario.p1.getId()).andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/v1/lancamentos/{id}/registrar-sem-titulo", l7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categoria\": \"Adiantamento de cliente\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REGISTRADO_SEM_TITULO"))
                .andExpect(jsonPath("$.origem").value("MANUAL"))
                .andExpect(jsonPath("$.categoria").value("Adiantamento de cliente"));
    }

    @Test
    void tituloJaBaixadoOuLancamentoJaConciliadoRespondem409() throws Exception {
        long l5 = porFitid.get("202611110002");
        long l4 = porFitid.get("202611110001");

        conciliar(l5, cenario.r2.getId()) // R2 was settled by L4
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Título já baixado"));
        conciliar(l4, cenario.r3.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Operação inválida para o status atual"));
        conciliar(l5, 999_999).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/lancamentos/{id}/conciliar", l5).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejeitarAsSugestoesDeixaOLancamentoPendente() throws Exception {
        long l5 = porFitid.get("202611110002");

        acao(l5, "rejeitar-sugestoes")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.sugestoes", hasSize(0)));
        acao(l5, "rejeitar-sugestoes").andExpect(status().isConflict());
    }

    @Test
    void listaPorStatusEPeriodoEResumeOMes() throws Exception { // RF09, RF14
        long contaId = cenario.conta.getId();

        mvc.perform(get("/api/v1/contas/{id}/lancamentos?status=CONCILIADO", contaId))
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/v1/contas/{id}/lancamentos?de=2026-11-11&ate=2026-11-11", contaId))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].historico").value("PIX RECEBIDO PADARIA BOM GRÃO"));
        mvc.perform(get("/api/v1/contas/{id}/lancamentos", 999_999)).andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/contas/{id}/resumo?mes=2026-11", contaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mes").value("2026-11"))
                .andExpect(jsonPath("$.creditosConciliados").value(2140.00))
                .andExpect(jsonPath("$.debitosConciliados").value(-4138.25))
                .andExpect(jsonPath("$.conciliados").value(4))
                .andExpect(jsonPath("$.registradosSemTitulo").value(1))
                .andExpect(jsonPath("$.sugestoes").value(1))
                .andExpect(jsonPath("$.pendentes").value(1));
        mvc.perform(get("/api/v1/contas/{id}/resumo?mes=novembro", contaId)).andExpect(status().isBadRequest());
    }

    private ResultActions conciliar(long lancamentoId, long tituloId) throws Exception {
        return mvc.perform(post("/api/v1/lancamentos/{id}/conciliar", lancamentoId)
                .contentType(MediaType.APPLICATION_JSON).content("{\"tituloId\": %d}".formatted(tituloId)));
    }

    private ResultActions acao(long lancamentoId, String acao) throws Exception {
        return mvc.perform(post("/api/v1/lancamentos/{id}/" + acao, lancamentoId));
    }

    private void aguardarFim(long id) throws InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)) {
            if (importacaoRepository.findById(id).orElseThrow().getStatus() == StatusImportacao.CONCLUIDA) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("A importação %d não concluiu em 10 s".formatted(id));
    }
}
