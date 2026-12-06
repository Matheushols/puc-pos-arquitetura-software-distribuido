package br.pucminas.despacha.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 15 end to end, with the three real plugins and H2: the values must match the document exactly. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(RelogioDeTeste.Configuracao.class)
class CotacoesSecao15IntegracaoTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    RelogioDeTeste relogio;

    private CenarioSecao15 cenario;
    private long lojaId;

    @BeforeEach
    void montar() throws Exception {
        BancoDeTeste.limpar(jdbc);
        relogio.voltarAoInicio();
        cenario = new CenarioSecao15(mvc);
        lojaId = cenario.montar();
    }

    @Test
    void cotacaoAKitDePresentesParaSalvador() throws Exception { // 15.2
        ResultActions resposta = cenario.cotar(lojaId, CenarioSecao15.COTACAO_A)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/cotacoes/")))
                .andExpect(jsonPath("$.expiraEm").value("2026-12-06T15:00:00Z"))
                .andExpect(jsonPath("$.destino.cep").value("40140110"))
                .andExpect(jsonPath("$.destino.cidade").value("Salvador"))
                .andExpect(jsonPath("$.destino.uf").value("BA"))
                .andExpect(jsonPath("$.destino.capital").value(true))
                .andExpect(jsonPath("$.pacote.pesoRealKg").value(1.80))
                .andExpect(jsonPath("$.pacote.pesoCubadoKg").value(1.50))
                .andExpect(jsonPath("$.pacote.pesoTaxadoKg").value(2.00))
                .andExpect(jsonPath("$.opcoes[*].transportadora").value(contains("Rota Postal", "Ponto Retira", "Jato Expresso")))
                .andExpect(jsonPath("$.opcoes[*].servico").value(contains("Econômico", "Retirada", "Expresso")))
                .andExpect(jsonPath("$.opcoes[*].modalidade").value(contains("DOMICILIO", "RETIRADA", "DOMICILIO")))
                .andExpect(jsonPath("$.opcoes[*].precoOriginal").value(contains(27.50, 21.40, 66.92)))
                .andExpect(jsonPath("$.opcoes[*].precoFinal").value(contains(0.00, 21.40, 66.92)))
                .andExpect(jsonPath("$.opcoes[*].gratis").value(contains(true, false, false)))
                .andExpect(jsonPath("$.opcoes[*].prazoDiasUteis").value(contains(5, 7, 2)))
                .andExpect(jsonPath("$.opcoes[0].destaques").value(contains("MAIS_BARATA")))
                .andExpect(jsonPath("$.opcoes[1].destaques", empty()))
                .andExpect(jsonPath("$.opcoes[2].destaques").value(contains("MAIS_RAPIDA")))
                .andExpect(jsonPath("$.resultadosPorPlugin[*].plugin").value(contains("rota-postal", "jato-expresso", "ponto-retira")))
                .andExpect(jsonPath("$.resultadosPorPlugin[*].status").value(contains("ATENDE", "ATENDE", "ATENDE")))
                .andExpect(jsonPath("$.resultadosPorPlugin[0].motivo").doesNotExist())
                .andExpect(jsonPath("$.avisos", empty()));

        String corpo = resposta.andReturn().getResponse().getContentAsString();
        assertThat(corpo).contains("\"precoFinal\":0.00", "\"pesoTaxadoKg\":2.00");

        long cotacaoId = CenarioSecao15.id(resposta);
        mvc.perform(get("/api/v1/cotacoes/{id}", cotacaoId))
                .andExpect(status().isOk())
                .andExpect(content().json(corpo, true));
    }

    @Test
    void cotacaoBCaixaGrandeELeveParaMontesClaros() throws Exception { // 15.3
        cenario.cotar(lojaId, CenarioSecao15.COTACAO_B)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pacote.pesoRealKg").value(2.00))
                .andExpect(jsonPath("$.pacote.pesoCubadoKg").value(6.00))
                .andExpect(jsonPath("$.pacote.pesoTaxadoKg").value(6.00))
                .andExpect(jsonPath("$.opcoes", hasSize(1)))
                .andExpect(jsonPath("$.opcoes[0].transportadora").value("Rota Postal"))
                .andExpect(jsonPath("$.opcoes[0].servico").value("Econômico"))
                .andExpect(jsonPath("$.opcoes[0].precoFinal").value(39.90))
                .andExpect(jsonPath("$.opcoes[0].gratis").value(false))
                .andExpect(jsonPath("$.opcoes[0].prazoDiasUteis").value(5))
                .andExpect(jsonPath("$.opcoes[0].destaques").value(contains("MAIS_BARATA", "MAIS_RAPIDA")))
                .andExpect(jsonPath("$.resultadosPorPlugin[*].status").value(contains("ATENDE", "NAO_ATENDE", "NAO_ATENDE")))
                .andExpect(jsonPath("$.resultadosPorPlugin[1].motivo").value("Destino não é capital"))
                .andExpect(jsonPath("$.resultadosPorPlugin[2].motivo").value("Soma das dimensões (100 cm) acima de 90 cm"));
    }

    @Test
    void criaOEnvioDaOpcaoGratisECancela() throws Exception { // 15.5, RF08, RF09
        ResultActions cotacao = cenario.cotar(lojaId, CenarioSecao15.COTACAO_A);
        long cotacaoId = CenarioSecao15.id(cotacao);
        long opcaoGratis = CenarioSecao15.lerLong(cotacao, "$.opcoes[0].id");

        ResultActions envio = cenario.enviar(post("/api/v1/cotacoes/{id}/envio", cotacaoId),
                "{\"opcaoId\": %d, \"numeroPedidoLoja\": \"FI-10452\"}".formatted(opcaoGratis))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/envios/")))
                .andExpect(jsonPath("$.cotacaoId").value(cotacaoId))
                .andExpect(jsonPath("$.transportadora").value("Rota Postal"))
                .andExpect(jsonPath("$.servico").value("Econômico"))
                .andExpect(jsonPath("$.precoCobrado").value(0.00))
                .andExpect(jsonPath("$.status").value("CRIADO"))
                .andExpect(jsonPath("$.codigoRastreio", startsWith("RP20261206")))
                .andExpect(jsonPath("$.etiqueta", containsString("FI-10452")));
        long envioId = CenarioSecao15.id(envio);
        mvc.perform(get("/api/v1/envios/{id}", envioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoRastreio", endsWith("%05d".formatted(envioId))));

        cenario.enviar(post("/api/v1/cotacoes/{id}/envio", cotacaoId),
                "{\"opcaoId\": %d, \"numeroPedidoLoja\": \"FI-10453\"}".formatted(opcaoGratis))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Cotação já utilizada")); // T26

        mvc.perform(post("/api/v1/envios/{id}/cancelar", envioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.canceladoEm").value("2026-12-06T14:30:00Z"));
        mvc.perform(post("/api/v1/envios/{id}/cancelar", envioId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Envio já cancelado"));
    }

    @Test
    void cotacaoDeTrintaEUmMinutosNaoGeraEnvio() throws Exception { // T25
        ResultActions cotacao = cenario.cotar(lojaId, CenarioSecao15.COTACAO_A);
        long cotacaoId = CenarioSecao15.id(cotacao);
        long opcaoId = CenarioSecao15.lerLong(cotacao, "$.opcoes[0].id");
        relogio.avancar(Duration.ofMinutes(31));

        cenario.enviar(post("/api/v1/cotacoes/{id}/envio", cotacaoId),
                "{\"opcaoId\": %d, \"numeroPedidoLoja\": \"FI-1\"}".formatted(opcaoId))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.title").value("Cotação expirada"));
    }
}
