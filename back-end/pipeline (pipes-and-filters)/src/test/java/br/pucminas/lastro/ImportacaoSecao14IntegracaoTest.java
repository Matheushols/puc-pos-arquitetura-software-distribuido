package br.pucminas.lastro;

import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.dominio.LayoutCsv;
import br.pucminas.lastro.dominio.StatusImportacao;
import br.pucminas.lastro.dominio.StatusLancamento;
import br.pucminas.lastro.dominio.StatusTitulo;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ContatoRepository;
import br.pucminas.lastro.persistencia.ImportacaoRepository;
import br.pucminas.lastro.persistencia.LancamentoRepository;
import br.pucminas.lastro.persistencia.RegraCategorizacaoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import br.pucminas.lastro.pipeline.filtros.Extratos;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.Charset;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 14 end to end: upload, asynchronous pipeline, H2, and the API reading the outcome. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ImportacaoSecao14IntegracaoTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate transacao;
    @Autowired
    ContaBancariaRepository contas;
    @Autowired
    ContatoRepository contatos;
    @Autowired
    TituloRepository titulos;
    @Autowired
    RegraCategorizacaoRepository regras;
    @Autowired
    ImportacaoRepository importacoes;
    @Autowired
    LancamentoRepository lancamentos;

    private CenarioSecao14 cenario;

    @BeforeEach
    void prepararCenario() {
        BancoDeTeste.limpar(jdbc);
        cenario = new CenarioSecao14(contas, contatos, titulos, regras);
    }

    @Test
    void oExtratoDaSecao14ProduzOResultadoDaTabela143() throws Exception { // T24
        long id = importar(Extratos.ler(Extratos.SECAO_14), "extrato-2026-11-09-a-13.ofx");

        aguardarFim(id);

        mvc.perform(get("/api/v1/importacoes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.formato").value("OFX_1"))
                .andExpect(jsonPath("$.conta.apelido").value("Banco Horizonte - CC 12345-6"))
                .andExpect(jsonPath("$.periodo.de").value("2026-11-09"))
                .andExpect(jsonPath("$.periodo.ate").value("2026-11-13"))
                .andExpect(jsonPath("$.resumo.lidos").value(8))
                .andExpect(jsonPath("$.resumo.quarentena").value(1))
                .andExpect(jsonPath("$.resumo.duplicados").value(0))
                .andExpect(jsonPath("$.resumo.conciliadosAutomaticamente").value(4))
                .andExpect(jsonPath("$.resumo.registradosSemTitulo").value(1))
                .andExpect(jsonPath("$.resumo.sugestoes").value(1))
                .andExpect(jsonPath("$.resumo.pendentes").value(1))
                .andExpect(jsonPath("$.metricas[*].filtro").value(contains("LeitorOfx",
                        "Normalizador", "Validador", "Deduplicador", "Categorizador", "Conciliador", "Gravador",
                        "GravadorQuarentena")))
                .andExpect(jsonPath("$.metricas[*].entradas").value(contains(0, 8, 8, 7, 7, 7, 7, 1)))
                .andExpect(jsonPath("$.metricas[*].saidas").value(contains(8, 8, 7, 7, 7, 7, 0, 0)))
                .andExpect(jsonPath("$.metricas[*].descartes").value(contains(0, 0, 1, 0, 0, 0, 0, 0)));

        mvc.perform(get("/api/v1/importacoes/{id}/quarentena", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].linha").value(8))
                .andExpect(jsonPath("$[0].motivo").value("valor zero"));

        transacao.executeWithoutResult(status -> {
            Map<String, Lancamento> porFitid = lancamentos.findAll().stream()
                    .collect(Collectors.toMap(Lancamento::getFitid, lancamento -> lancamento));
            assertThat(conciliadoCom(porFitid.get("202611090001"))).isEqualTo(cenario.r1.getId()); // L1: 96
            assertThat(porFitid.get("202611090001").getPontuacao()).isEqualTo(96);
            assertThat(porFitid.get("202611090002").getStatus()).isEqualTo(StatusLancamento.REGISTRADO_SEM_TITULO);
            assertThat(porFitid.get("202611090002").getCategoria()).isEqualTo("Despesas bancárias");
            assertThat(conciliadoCom(porFitid.get("202611100001"))).isEqualTo(cenario.p1.getId()); // L3: 100
            assertThat(conciliadoCom(porFitid.get("202611110001"))).isEqualTo(cenario.r2.getId()); // L4: 100
            Lancamento l5 = porFitid.get("202611110002");
            assertThat(l5.getStatus()).isEqualTo(StatusLancamento.SUGESTAO);
            assertThat(l5.getSugestoes()).singleElement().satisfies(sugestao -> {
                assertThat(sugestao.getTitulo().getId()).isEqualTo(cenario.r3.getId()); // R2 was reserved by L4
                assertThat(sugestao.getPontuacao()).isEqualTo(66);
            });
            assertThat(conciliadoCom(porFitid.get("202611120001"))).isEqualTo(cenario.p2.getId()); // L6: 100
            assertThat(porFitid.get("202611130001").getStatus()).isEqualTo(StatusLancamento.PENDENTE); // L7
            assertThat(porFitid).doesNotContainKey("202611130002"); // L8 is in the quarantine
        });
        assertThat(titulos.findAll()).extracting(titulo -> titulo.getId() + ":" + titulo.getStatus())
                .containsExactlyInAnyOrder(
                        cenario.r1.getId() + ":" + StatusTitulo.BAIXADO, cenario.r2.getId() + ":" + StatusTitulo.BAIXADO,
                        cenario.r3.getId() + ":" + StatusTitulo.ABERTO, cenario.r4.getId() + ":" + StatusTitulo.ABERTO,
                        cenario.p1.getId() + ":" + StatusTitulo.BAIXADO, cenario.p2.getId() + ":" + StatusTitulo.BAIXADO);
    }

    @Test
    void oCsvEquivalenteNumaContaComLayoutProduzOMesmoResumo() throws Exception { // step 10 of section 19
        ContaBancaria contaCsv = contas.save(new ContaBancaria("Banco Horizonte - CSV", "999", "0001", "12345-6",
                new LayoutCsv(";", 1, 1, 2, 3, "dd/MM/yyyy", "windows-1252")));
        String corpo = mvc.perform(multipart("/api/v1/contas/{id}/importacoes", contaCsv.getId())
                        .file(new MockMultipartFile("arquivo", "extrato.csv", "text/csv",
                                Extratos.ler("torra-mineira-2026-11-09-a-13.csv"))))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(corpo, "$.id")).longValue();

        aguardarFim(id);

        mvc.perform(get("/api/v1/importacoes/{id}", id))
                .andExpect(jsonPath("$.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.formato").value("CSV"))
                .andExpect(jsonPath("$.metricas[0].filtro").value("LeitorCsv"))
                .andExpect(jsonPath("$.resumo.lidos").value(8))
                .andExpect(jsonPath("$.resumo.quarentena").value(1))
                .andExpect(jsonPath("$.resumo.conciliadosAutomaticamente").value(4))
                .andExpect(jsonPath("$.resumo.registradosSemTitulo").value(1))
                .andExpect(jsonPath("$.resumo.sugestoes").value(1))
                .andExpect(jsonPath("$.resumo.pendentes").value(1));
    }

    @Test
    void oMesmoArquivoDuasVezesNemComecaOPipeline() throws Exception { // T19, RN02
        byte[] extrato = Extratos.ler(Extratos.SECAO_14);
        long primeira = importar(extrato, "extrato.ofx");
        aguardarFim(primeira);

        enviar(extrato, "copia.ofx")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/erros/arquivo-ja-importado"))
                .andExpect(jsonPath("$.title").value("Arquivo já importado"))
                .andExpect(jsonPath("$.detail").value("Este arquivo já foi importado nesta conta (importação %d).".formatted(primeira)))
                .andExpect(jsonPath("$.instance").value("/api/v1/contas/%d/importacoes".formatted(cenario.conta.getId())));
        assertThat(importacoes.count()).isEqualTo(1);
    }

    @Test
    void umExtratoQueSeSobrepoeDescartaOQueJaFoiGravado() throws Exception { // section 14.6
        aguardarFim(importar(Extratos.ler(Extratos.SECAO_14), "semana-1.ofx"));

        long segunda = importar(semanaSeguinte(), "semana-2.ofx");
        aguardarFim(segunda);

        mvc.perform(get("/api/v1/importacoes/{id}", segunda))
                .andExpect(jsonPath("$.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.resumo.lidos").value(4))
                .andExpect(jsonPath("$.resumo.quarentena").value(1))
                .andExpect(jsonPath("$.resumo.duplicados").value(2))
                .andExpect(jsonPath("$.metricas[3].filtro").value("Deduplicador"))
                .andExpect(jsonPath("$.metricas[3].descartes").value(2))
                .andExpect(jsonPath("$.metricas[4].entradas").value(1));
        assertThat(lancamentos.countByImportacaoId(segunda)).isEqualTo(1);
    }

    @Test
    void respondeComLocationEStatusRecebida() throws Exception {
        String corpo = enviar(Extratos.ler(Extratos.SECAO_14), "extrato.ofx")
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", containsString("/api/v1/importacoes/")))
                .andExpect(jsonPath("$.status").value("RECEBIDA"))
                .andReturn().getResponse().getContentAsString();

        // Lets the background pipeline finish before the next test cleans the database.
        aguardarFim(((Number) JsonPath.read(corpo, "$.id")).longValue());
    }

    @Test
    void guardaSoONomeDoArquivoSemOCaminho() throws Exception {
        long id = importar(Extratos.ler(Extratos.SECAO_14), "../../etc/extrato.ofx");
        aguardarFim(id);

        mvc.perform(get("/api/v1/importacoes/{id}", id)).andExpect(jsonPath("$.arquivo").value("extrato.ofx"));
    }

    @Test
    void recusaExtratoDeOutraContaComXxeSemFormatoOuGrandeDemais() throws Exception { // T20, T21
        String outraConta = new String(Extratos.ler(Extratos.SECAO_14), Charset.forName("windows-1252"))
                .replace("<ACCTID>12345-6", "<ACCTID>99999-9");
        enviar(outraConta.getBytes(Charset.forName("windows-1252")), "outra.ofx")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Extrato de outra conta"));
        enviar(Extratos.ler("ofx2-xxe.ofx"), "xxe.ofx")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Extrato inválido"))
                .andExpect(jsonPath("$.detail", not(containsString("root"))));
        enviar("data;valor\n09/11/2026;1,00".getBytes(), "extrato.ofx")
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Formato de extrato não suportado"));
        enviar(new byte[5 * 1024 * 1024 + 1], "grande.ofx")
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.title").value("Arquivo grande demais"));
        assertThat(importacoes.count()).isZero();
    }

    @Test
    void contaOuImportacaoInexistentesRespondem404() throws Exception {
        mvc.perform(multipart("/api/v1/contas/{id}/importacoes", 999_999)
                        .file(new MockMultipartFile("arquivo", "x.ofx", null, Extratos.ler(Extratos.SECAO_14))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/importacoes/{id}", 999_999)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/importacoes/{id}/quarentena", 999_999)).andExpect(status().isNotFound());
    }

    @Test
    void semOCampoArquivoResponde400() throws Exception {
        mvc.perform(multipart("/api/v1/contas/{id}/importacoes", cenario.conta.getId())
                        .file(new MockMultipartFile("outro", "x.ofx", null, new byte[]{1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(endsWith("arquivo.")));
    }

    /** Week of 12/11 to 18/11: L6, L7 and L8 again with the same FITIDs, plus one new entry. */
    private static byte[] semanaSeguinte() {
        String extrato = new String(Extratos.ler(Extratos.SECAO_14), Charset.forName("windows-1252"));
        String cabecalho = extrato.substring(0, extrato.indexOf("<STMTTRN>"))
                .replace("<DTSTART>20261109000000", "<DTSTART>20261112000000")
                .replace("<DTEND>20261113235959", "<DTEND>20261118235959");
        String repetidos = extrato.lines().filter(linha -> linha.contains("<FITID>2026111")
                        && (linha.contains("202611120001") || linha.contains("202611130001") || linha.contains("202611130002")))
                .collect(Collectors.joining("\r\n"));
        String novo = "<STMTTRN><TRNTYPE>DEBIT<DTPOSTED>20261116000000[-3:BRT]<TRNAMT>-30.00<FITID>202611160001"
                + "<MEMO>COMPRA PAPELARIA</STMTTRN>";
        String fim = extrato.substring(extrato.indexOf("</BANKTRANLIST>"));
        return (cabecalho + repetidos + "\r\n" + novo + "\r\n" + fim).getBytes(Charset.forName("windows-1252"));
    }

    private static Long conciliadoCom(Lancamento lancamento) {
        assertThat(lancamento.getStatus()).isEqualTo(StatusLancamento.CONCILIADO);
        return lancamento.getTitulo().getId();
    }

    private ResultActions enviar(byte[] conteudo, String nome) throws Exception {
        return mvc.perform(multipart("/api/v1/contas/{id}/importacoes", cenario.conta.getId())
                .file(new MockMultipartFile("arquivo", nome, "application/octet-stream", conteudo)));
    }

    private long importar(byte[] conteudo, String nome) throws Exception {
        String corpo = enviar(conteudo, nome).andExpect(status().isAccepted()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(corpo, "$.id")).longValue();
    }

    private void aguardarFim(long id) throws InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)) {
            Importacao importacao = importacoes.findById(id).orElseThrow();
            if (List.of(StatusImportacao.CONCLUIDA, StatusImportacao.FALHOU).contains(importacao.getStatus())) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("A importação %d não terminou em 10 s".formatted(id));
    }
}
