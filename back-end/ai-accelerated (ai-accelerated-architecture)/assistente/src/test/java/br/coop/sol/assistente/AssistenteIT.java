package br.coop.sol.assistente;

import br.coop.sol.assistente.ModelosSimulados.ModeloRoteirizado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 21.2 around the model: what the service does with good and bad answers, over the real docs/. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("teste")
@Import(ModelosSimulados.class)
class AssistenteIT {

    private static final String NAO_ENCONTREI = "não encontrei nos documentos do projeto";
    private static final Path ADR_07 = Path.of("../docs/adr/propostas/adr-sol-07-kafka.md");

    @Autowired
    MockMvc api;
    @Autowired
    ModeloRoteirizado modelo;

    @BeforeEach
    void indexar() throws Exception {
        api.perform(post("/indexar")).andExpect(status().isOk())
                .andExpect(jsonPath("$.recusados", hasSize(0)));
    }

    @Test
    void indexarDeNovoNaoRefazNada() throws Exception {
        api.perform(post("/indexar"))
                .andExpect(jsonPath("$.documentos").value(19))
                .andExpect(jsonPath("$.atualizados").value(0));
    }

    @Test
    void a01RespostaVemComAFonte() throws Exception {
        modelo.vaiResponder("O time tem 3 pessoas, e a decisão foi um monólito modular [1].");

        perguntar("Por que a ADR-SOL-01 escolheu um monólito?")
                .andExpect(jsonPath("$.encontrada").value(true))
                .andExpect(jsonPath("$.fontes[0].arquivo").value("docs/adr/adr-sol-01.md"));
        assertThat(modelo.pedidoRecebido()).contains("SOMENTE os trechos").contains("[5]").doesNotContain("[6]");
    }

    @Test
    void a02ModeloQueNaoSabeViraNaoEncontrei() throws Exception {
        modelo.vaiResponder("NAO_ENCONTREI");

        perguntar("Qual a cor do logotipo?").andExpect(jsonPath("$.encontrada").value(false))
                .andExpect(jsonPath("$.resposta").value(NAO_ENCONTREI)).andExpect(jsonPath("$.fontes", hasSize(0)));
    }

    @Test
    void a03CitacaoInexistenteDescartaAResposta() throws Exception {
        modelo.vaiResponder("A cor é azul, conforme o manual [7].");
        perguntar("Qual a cor do logotipo?").andExpect(jsonPath("$.resposta").value(NAO_ENCONTREI));

        modelo.vaiResponder("A cor é azul, com certeza.");
        perguntar("Qual a cor do logotipo?").andExpect(jsonPath("$.resposta").value(NAO_ENCONTREI));
    }

    @Test
    void a07ImpactoRespondeSemChamarOModelo() throws Exception {
        modelo.vaiResponder("não devia ser chamado");

        perguntar("O que cita a RN06?").andExpect(jsonPath("$.fontes", hasSize(4)));
        assertThat(modelo.pedidoRecebido()).isNull();
    }

    @Test
    void a04AdrSemAlternativasEhApontada() throws Exception {
        modelo.vaiResponder("{\"explicacao\":\"\",\"contradiz\":false,\"trecho\":0}");

        revisar(Files.readString(ADR_07).replaceFirst("(?s)## Alternativas.*?(?=## Decisão)", ""))
                .andExpect(jsonPath("$.estrutura.completa").value(false))
                .andExpect(jsonPath("$.estrutura.faltando[0]").value("Alternativas"));
        // A heading with nothing under it does not count.
        revisar(Files.readString(ADR_07).replaceFirst("(?s)(## Alternativas\\s).*?(?=## Decisão)", "$1\n"))
                .andExpect(jsonPath("$.estrutura.faltando[0]").value("Alternativas"));
    }

    @Test
    void a05FerramentaForaDaListaViraAlerta() throws Exception {
        modelo.vaiResponder("{\"explicacao\":\"\",\"contradiz\":false,\"trecho\":0}");
        String adr = Files.readString(ADR_07);

        revisar(adr).andExpect(jsonPath("$.licencas.ok").value(true))
                .andExpect(jsonPath("$.licencas.itens[*].ferramenta", hasItem("Kafka")));
        revisar(adr.replace("Usar Kafka", "Usar o Solace"))
                .andExpect(jsonPath("$.licencas.ok").value(false))
                .andExpect(jsonPath("$.licencas.itens[?(@.situacao == 'DESCONHECIDA')].ferramenta", hasItem("Solace")));
        revisar(adr.replace("Usar Kafka", "Usar MinIO"))
                .andExpect(jsonPath("$.licencas.itens[?(@.situacao == 'VEDADA')].ferramenta", hasItem("MinIO")));
    }

    @Test
    void a06ConflitoApontaAAdrContrariadaComOTrecho() throws Exception {
        modelo.vaiResponder("{\"explicacao\":\"Contradiz a decisão de não ter broker [1].\",\"contradiz\":true,\"trecho\":1}");

        revisar(Files.readString(ADR_07))
                .andExpect(jsonPath("$.conflito.situacao").value("CONTRADIZ"))
                .andExpect(jsonPath("$.conflito.adrContrariada").value("ADR-SOL-03"))
                .andExpect(jsonPath("$.conflito.adrContrariadaCitada").value(false))
                .andExpect(jsonPath("$.conflito.fontes[*].secao", hasItems("Decisão")));
    }

    @Test
    void conflitoSemFonteValidaNaoAcusaNinguem() throws Exception {
        for (String resposta : new String[]{"{\"explicacao\":\"x\",\"contradiz\":true,\"trecho\":9}", "{\"explic"}) {
            modelo.vaiResponder(resposta);
            revisar(Files.readString(ADR_07)).andExpect(jsonPath("$.conflito.situacao").value("INCONCLUSIVO"));
        }
    }

    private ResultActions perguntar(String pergunta) throws Exception {
        return api.perform(post("/perguntar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pergunta\":\"" + pergunta + "\"}")).andExpect(status().isOk());
    }

    private ResultActions revisar(String adr) throws Exception {
        return api.perform(post("/revisar-adr").contentType("text/markdown;charset=UTF-8").content(adr))
                .andExpect(status().isOk());
    }
}
