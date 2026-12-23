package br.coop.sol.adesao;

import br.coop.sol.TesteDeIntegracao;
import br.coop.sol.geracao.MedicaoDaGeracao;
import br.coop.sol.geracao.Usina;
import br.coop.sol.geracao.Usinas;
import br.coop.sol.plataforma.erros.RegraViolada;
import br.coop.sol.plataforma.relogio.RelogioAjustavel;
import br.coop.sol.rateio.ListasDeRateio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RN01 to RN04 and RN09. Each test has its own plant of 1 kWp: 160.60 kWh expected per month. */
@TesteDeIntegracao
class AdesaoIT {

    private static final String NORTE = "Norte Energia";
    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    @Autowired
    Adesoes adesoes;
    @Autowired
    Usinas usinas;
    @Autowired
    ListasDeRateio listas;
    @Autowired
    MedicaoDaGeracao medicao;
    @Autowired
    RelogioAjustavel relogio;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    MockMvc api;

    @BeforeEach
    void maioDe2027() {
        em("2027-05-03");
    }

    @Test
    void rn01UnidadeDeOutraDistribuidoraEhRecusada() {
        UUID id = solicitar("Sul Energia", 50);

        assertThatThrownBy(() -> adesoes.aprovar(id, usina().id()))
                .isInstanceOfSatisfying(RegraViolada.class,
                        erro -> assertThat(erro.tipo()).isEqualTo("distribuidora-diferente"));
        assertThat(adesoes.porId(id).status()).isEqualTo(StatusAssinante.SOLICITADO);
    }

    /** 80% of 120 kWh is 59.77% of the plant: the second subscriber does not fit. */
    @Test
    void usinaCheiaLevaParaAEsperaEASaidaChamaOPrimeiroDaFila() {
        Usina usina = usina();
        UUID primeiro = aprovado(usina, 120);
        UUID segundo = solicitar(NORTE, 120);
        UUID terceiro = solicitar(NORTE, 20);
        assertThat(adesoes.aprovar(segundo, usina.id()).status()).isEqualTo(StatusAssinante.EM_ESPERA);
        em("2027-05-04");
        // The third one would fit, but does not overtake whoever is already waiting.
        assertThat(adesoes.aprovar(terceiro, usina.id()).status()).isEqualTo(StatusAssinante.EM_ESPERA);

        listas.gerar(usina.id());
        listas.registrarEnvio(usina.id(), YearMonth.of(2027, 6));
        em("2027-06-01");
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            adesoes.virarCiclo();
            assertThat(adesoes.porId(primeiro).status()).isEqualTo(StatusAssinante.ATIVO);
        });

        // RN09: 90 days from June 1st is August 30th, so September is the first cycle without the quota.
        Assinante saindo = adesoes.solicitarSaida(primeiro);
        assertThat(saindo.status()).isEqualTo(StatusAssinante.SAINDO);
        assertThat(saindo.saiEm()).isEqualTo(LocalDate.of(2027, 9, 1));
        assertThat(adesoes.porId(segundo)).satisfies(chamado -> {
            assertThat(chamado.status()).isEqualTo(StatusAssinante.APROVADO);
            assertThat(chamado.ativoDesde()).isEqualTo(LocalDate.of(2027, 9, 1));
        });
        assertThat(adesoes.porId(terceiro).status()).isEqualTo(StatusAssinante.APROVADO);

        em("2027-09-01");
        adesoes.virarCiclo();
        assertThat(adesoes.porId(primeiro).status()).isEqualTo(StatusAssinante.ENCERRADO);
        // RN04: approved, but no list with the second one was sent yet.
        assertThat(adesoes.porId(segundo).status()).isEqualTo(StatusAssinante.APROVADO);
    }

    @Test
    void rn04ListaEnviadaFechaOCiclo() {
        Usina usina = usina();
        aprovado(usina, 50);
        listas.gerar(usina.id());
        UUID depois = aprovado(usina, 50);
        assertThat(adesoes.porId(depois).ativoDesde()).isEqualTo(LocalDate.of(2027, 6, 1));
        assertThatThrownBy(() -> listas.registrarEnvio(usina.id(), YearMonth.of(2027, 6)))
                .hasMessageContaining("Gere a lista de novo");

        listas.gerar(usina.id());
        listas.registrarEnvio(usina.id(), YearMonth.of(2027, 6));

        assertThat(adesoes.porId(aprovado(usina, 20)).ativoDesde()).isEqualTo(LocalDate.of(2027, 7, 1));
        assertThatThrownBy(() -> listas.registrarEnvio(usina.id(), YearMonth.of(2027, 6)))
                .hasMessageContaining("já foi enviada");
    }

    @Test
    void rn02DezAprovacoesAoMesmoTempoNaoPassamDe100() throws Exception {
        Usina usina = usina();
        List<Callable<StatusAssinante>> aprovacoes = IntStream.range(0, 10).mapToObj(i -> solicitar(NORTE, 60))
                .<Callable<StatusAssinante>>map(id -> () -> adesoes.aprovar(id, usina.id()).status()).toList();

        try (var executor = Executors.newFixedThreadPool(10)) {
            for (var resultado : executor.invokeAll(aprovacoes)) {
                resultado.get();
            }
        }

        // 29.88% each: three fit.
        assertThat(listas.gerar(usina.id()).somaPercentuais()).isEqualByComparingTo("89.64");
    }

    /** RN02 also holds for whoever writes straight into the table. */
    @Test
    void rn02GatilhoRecusaSomaAcimaDe100() {
        UUID usina = UUID.randomUUID();
        String incluir = "INSERT INTO rateio.cota VALUES (?, ?, ?::date, ?)";
        jdbc.sql(incluir).params(usina, "A", "2027-06-01", 60).update();
        jdbc.sql(incluir).params(usina, "B", "2027-08-01", 40).update();

        // In June it would fit; in August, with B, it would not.
        assertThatThrownBy(() -> jdbc.sql(incluir).params(usina, "C", "2027-06-01", new BigDecimal("0.01")).update())
                .isInstanceOf(DataAccessException.class).hasMessageContaining("passa de 100%");
    }

    @Test
    void geracaoRecusaOImpossivelEFechaSoComTodosOsDias() {
        Usina usina = usina();
        LocalDate dia = LocalDate.of(2027, 4, 1);
        assertThatThrownBy(() -> medicao.registrar(usina.id(), dia, new BigDecimal("24.01")))
                .hasMessageContaining("não injeta mais que");
        assertThatThrownBy(() -> medicao.registrar(usina.id(), LocalDate.of(2027, 5, 4), BigDecimal.ONE))
                .hasMessageContaining("ainda não terminou");

        medicao.registrar(usina.id(), dia, BigDecimal.ONE);
        medicao.registrar(usina.id(), dia, BigDecimal.TWO);
        assertThatThrownBy(() -> medicao.fechar(usina.id(), YearMonth.of(2027, 4))).hasMessageContaining("29 dias");

        IntStream.rangeClosed(2, 30).forEach(d -> medicao.registrar(usina.id(), dia.withDayOfMonth(d), BigDecimal.ONE));
        assertThat(medicao.fechar(usina.id(), YearMonth.of(2027, 4)).injetadaKwh()).isEqualByComparingTo("31");
        assertThatThrownBy(() -> medicao.registrar(usina.id(), dia, BigDecimal.ONE)).hasMessageContaining("já foi fechado");
    }

    @Test
    void adesaoPublicaDevolveASenhaUmaVez() throws Exception {
        String corpo = """
                {"nome": "Rita Alves", "cpf": "529.982.247-25", "unidades": [{"numeroUc": "UC-RITA",
                 "distribuidora": "Norte Energia", "consumoKwh": [180,180,180,180,180,180,180,180,180,180,180,180]}]}""";

        String resposta = api.perform(post("/api/adesoes").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(resposta, "$.id");
        String senha = com.jayway.jsonpath.JsonPath.read(resposta, "$.senha");

        api.perform(get("/api/adesoes/{id}", id).with(httpBasic("UC-RITA", senha)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Rita Alves"));
        api.perform(get("/api/adesoes/{id}", solicitar(NORTE, 50)).with(httpBasic("UC-RITA", senha)))
                .andExpect(status().isForbidden());
        api.perform(post("/api/adesoes").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isConflict());
        api.perform(post("/api/adesoes").contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.replace("247-25", "247-26")))
                .andExpect(status().isUnprocessableEntity());
        api.perform(post("/api/adesoes").contentType(MediaType.APPLICATION_JSON).content(corpo.replace("[180,", "[")))
                .andExpect(status().isBadRequest());
    }

    private Usina usina() {
        return usinas.cadastrar("Usina " + SEQUENCIA.incrementAndGet(), BigDecimal.ONE, NORTE,
                LocalDate.of(2024, 8, 15), new BigDecimal("0.220"));
    }

    private UUID aprovado(Usina usina, int consumo) {
        UUID id = solicitar(NORTE, consumo);
        assertThat(adesoes.aprovar(id, usina.id()).status()).isEqualTo(StatusAssinante.APROVADO);
        return id;
    }

    private UUID solicitar(String distribuidora, int consumo) {
        int numero = SEQUENCIA.incrementAndGet();
        return adesoes.solicitar(new NovaAdesao("Pessoa " + numero, cpf(numero),
                List.of(new Unidade("TESTE-" + numero, distribuidora, BigDecimal.valueOf(consumo)))), null);
    }

    private static Cpf cpf(int numero) {
        return IntStream.range(0, 100).mapToObj(d -> "%09d%02d".formatted(700_000_000 + numero, d))
                .flatMap(candidato -> {
                    try {
                        return java.util.stream.Stream.of(new Cpf(candidato));
                    } catch (IllegalArgumentException invalido) {
                        return java.util.stream.Stream.empty();
                    }
                }).findFirst().orElseThrow();
    }

    private void em(String dia) {
        relogio.ajustarPara(OffsetDateTime.parse(dia + "T09:00:00-03:00").toInstant());
    }
}
