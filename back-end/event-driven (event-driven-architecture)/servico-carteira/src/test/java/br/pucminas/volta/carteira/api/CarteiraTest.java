package br.pucminas.volta.carteira.api;

import br.pucminas.volta.carteira.aplicacao.CacheDeSaldo;
import br.pucminas.volta.carteira.dominio.Saldo;
import br.pucminas.volta.carteira.seguranca.AssinaturaDeWebhook;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.carteira.SaldoAtualizado;
import br.pucminas.volta.eventos.carteira.SaqueFalhou;
import br.pucminas.volta.eventos.carteira.SaquePago;
import br.pucminas.volta.eventos.carteira.UsuarioCadastrado;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.testes.EventosPublicados;
import br.pucminas.volta.testes.InfraVolta;
import br.pucminas.volta.testes.ProdutorDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Carteira through its API and its events (T06, T20-T23). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CarteiraTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static EventosPublicados publicados;
    private static ProdutorDeTeste produtor;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    CacheDeSaldo cache;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_carteira", "svc_carteira");
        registro.add("volta.pix.atraso-retorno", () -> "200ms");
    }

    @BeforeAll
    static void observar() {
        publicados = EventosPublicados.observar(INFRA);
        produtor = new ProdutorDeTeste(INFRA);
    }

    @AfterAll
    static void encerrar() throws InterruptedException {
        produtor.close();
        publicados.close();
    }

    @Test
    void cadastroGuardaEmailEChavePixCifradosEPublicaSoIds() {
        JsonNode rafael = cadastrar("Rafael Souza", null);
        UUID id = UUID.fromString(rafael.get("id").asText());

        assertThat(rafael.get("codigoIndicacao").asText()).matches("RAFAEL-[2-9A-Z]{3}");
        assertThat(rafael.has("email")).isFalse();
        Map<String, Object> linha = jdbc.queryForMap("SELECT email_cifrado, chave_pix_cifrada FROM usuario WHERE id = ?", id);
        assertThat(linha.values()).noneMatch(valor -> valor.toString().contains("@"));
        Envelope<UsuarioCadastrado> evento = publicados.aguardar(UsuarioCadastrado.class, u -> u.usuarioId().equals(id));
        assertThat(evento.dados().indicadoPor()).isNull();
    }

    @Test
    void cadastroComCodigoDeIndicacaoGuardaQuemIndicou() {
        JsonNode rafael = cadastrar("Rafael", null);
        JsonNode bruna = cadastrar("Bruna", rafael.get("codigoIndicacao").asText().toLowerCase());

        assertThat(bruna.get("indicadoPor").asText()).isEqualTo(rafael.get("id").asText());
        UUID brunaId = UUID.fromString(bruna.get("id").asText());
        assertThat(publicados.aguardar(UsuarioCadastrado.class, u -> u.usuarioId().equals(brunaId)).dados().indicadoPor())
                .hasToString(rafael.get("id").asText());
    }

    @Test
    void codigoInexistenteEEmailRepetidoSaoRecusados() {
        String email = "repetido-" + UUID.randomUUID() + "@exemplo.com";
        assertThat(http.postForEntity("/api/v1/usuarios", corpo("Ana", email, "NAOEXISTE-123"), JsonNode.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(http.postForEntity("/api/v1/usuarios", corpo("Ana", email, null), JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(http.postForEntity("/api/v1/usuarios", corpo("Ana", email.toUpperCase(), null), JsonNode.class)
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void cashbackLiberadoEntregueDuasVezesGeraUmLancamento() {
        UUID usuario = novoUsuario();
        UUID cashback = UUID.randomUUID();
        UUID compra = UUID.randomUUID();
        Envelope<CashbackPendenteCriado> pendente = Envelope.novo(
                new CashbackPendenteCriado(cashback, compra, usuario, new BigDecimal("23.99")), "servico-cashback",
                Causa.inicial(), Instant.now());
        Envelope<CashbackLiberado> liberado = Envelope.novo(
                new CashbackLiberado(cashback, compra, usuario, new BigDecimal("23.99")), "servico-cashback",
                Causa.de(pendente), Instant.now());

        produtor.publicar(pendente);
        produtor.publicar(liberado);
        produtor.publicar(liberado);
        aguardarVersao(usuario, 2);
        // Wait for a later entry of the same user: the repeated event was already applied by then.
        produtor.publicar(Envelope.novo(new CashbackEstornado(UUID.randomUUID(), UUID.randomUUID(), usuario,
                new BigDecimal("0.01")), "servico-cashback", Causa.inicial(), Instant.now()));
        aguardarVersao(usuario, 3);

        assertThat(lancamentos(usuario, "CASHBACK_LIBERADO")).isEqualTo(1);
        JsonNode saldo = saldo(usuario);
        assertThat(saldo.get("disponivel").decimalValue()).isEqualByComparingTo("23.99");
        assertThat(saldo.get("pendente").decimalValue()).isEqualByComparingTo("-0.01");
    }

    @Test
    void bonusDeIndicacaoCreditaOsDois() {
        UUID indicador = novoUsuario();
        UUID indicado = novoUsuario();

        produtor.publicar(Envelope.novo(new BonusIndicacaoConcedido(indicador, indicado, new BigDecimal("10.00"),
                new BigDecimal("5.00"), UUID.randomUUID()), "servico-engajamento", Causa.inicial(), Instant.now()));

        aguardarVersao(indicador, 1);
        aguardarVersao(indicado, 1);
        assertThat(saldo(indicador).get("disponivel").decimalValue()).isEqualByComparingTo("10.00");
        assertThat(saldo(indicado).get("disponivel").decimalValue()).isEqualByComparingTo("5.00");
    }

    @Test
    void saldoVemDoCacheEComRedisVazioVemDoBanco() {
        UUID usuario = comDisponivel("50.00");
        await().until(() -> "cache".equals(saldo(usuario).get("fonte").asText()));

        INFRA.limparRedis();

        JsonNode doBanco = saldo(usuario);
        assertThat(doBanco.get("fonte").asText()).isEqualTo("banco");
        assertThat(doBanco.get("disponivel").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(saldo(usuario).get("fonte").asText()).as("a leitura do banco repõe o cache").isEqualTo("cache");
    }

    @Test
    void saldoSemRedisContinuaRespondendoPeloBanco() {
        UUID usuario = comDisponivel("30.00");
        INFRA.pausarRedis();
        try {
            JsonNode saldo = saldo(usuario);
            assertThat(saldo.get("fonte").asText()).isEqualTo("banco");
            assertThat(saldo.get("disponivel").decimalValue()).isEqualByComparingTo("30.00");
        } finally {
            INFRA.retomarRedis();
        }
    }

    @Test
    void saqueDe1999ERecusado() {
        UUID usuario = comDisponivel("50.00");

        ResponseEntity<JsonNode> resposta = sacar(usuario, "19.99");

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(resposta.getBody().get("detail").asText()).contains("mínimo");
    }

    @Test
    void saqueAcimaDoDisponivelERecusado() {
        UUID usuario = comDisponivel("25.00");

        assertThat(sacar(usuario, "25.01").getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void doisSaquesSimultaneosUmAceitoOutro409() throws Exception {
        UUID usuario = comDisponivel("100.00");
        CountDownLatch largada = new CountDownLatch(1);

        List<CompletableFuture<HttpStatus>> pedidos = List.of(1, 2).stream()
                .map(i -> CompletableFuture.supplyAsync(() -> {
                    aguardar(largada);
                    return HttpStatus.valueOf(sacar(usuario, "30.00").getStatusCode().value());
                })).toList();
        largada.countDown();

        List<HttpStatus> status = pedidos.stream().map(CompletableFuture::join).toList();
        assertThat(status).containsExactlyInAnyOrder(HttpStatus.ACCEPTED, HttpStatus.CONFLICT);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM saque WHERE usuario_id = ?", Integer.class, usuario))
                .isEqualTo(1);
    }

    @Test
    void saquePagoPeloPixSimuladoTiraDoDisponivel() {
        UUID usuario = comDisponivel("60.00");

        JsonNode saque = sacar(usuario, "40.00").getBody();

        UUID saqueId = UUID.fromString(saque.get("saqueId").asText());
        publicados.aguardar(SaquePago.class, s -> s.saqueId().equals(saqueId));
        await().until(() -> "PAGO".equals(statusDoSaque(saqueId)));
        assertThat(saldoDoBanco(usuario)).isEqualByComparingTo("20.00");
    }

    @Test
    void pixQueFalhaDevolveOSaldoAoDisponivel() {
        UUID usuario = comDisponivel("60.00", "rafael@falha.pix");

        JsonNode saque = sacar(usuario, "40.00").getBody();

        UUID saqueId = UUID.fromString(saque.get("saqueId").asText());
        Envelope<SaqueFalhou> falhou = publicados.aguardar(SaqueFalhou.class, s -> s.saqueId().equals(saqueId));
        assertThat(falhou.dados().motivo()).isNotBlank();
        await().until(() -> "FALHOU".equals(statusDoSaque(saqueId)));
        assertThat(saldoDoBanco(usuario)).isEqualByComparingTo("60.00");
        assertThat(lancamentos(usuario, "SAQUE_ESTORNO")).isEqualTo(1);
        assertThat(sacar(usuario, "60.00").getStatusCode()).as("o saque terminou, outro pode ser pedido")
                .isEqualTo(HttpStatus.ACCEPTED);
    }

    @Test
    void retornoDoPixRepetidoNaoMudaNadaESemAssinaturaE401() {
        UUID usuario = comDisponivel("60.00", "repete@falha.pix");
        UUID saqueId = UUID.fromString(sacar(usuario, "40.00").getBody().get("saqueId").asText());
        await().until(() -> "FALHOU".equals(statusDoSaque(saqueId)));
        String idPix = jdbc.queryForObject("SELECT id_pix FROM saque WHERE id = ?", String.class, saqueId);
        String corpo = "{\"idPix\":\"" + idPix + "\",\"status\":\"FALHOU\",\"motivo\":\"de novo\"}";

        assertThat(webhookPix(corpo, true).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(webhookPix(corpo, false).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(lancamentos(usuario, "SAQUE_ESTORNO")).isEqualTo(1);
        assertThat(saldoDoBanco(usuario)).isEqualByComparingTo("60.00");
    }

    @Test
    void escritasForaDeOrdemNoCachePrevaleceAMaiorVersao() {
        UUID usuario = UUID.randomUUID();
        Instant agora = Instant.now();

        assertThat(cache.gravar(usuario, new Saldo(new BigDecimal("30.00"), BigDecimal.ZERO, 7), agora)).isTrue();
        assertThat(cache.gravar(usuario, new Saldo(new BigDecimal("10.00"), BigDecimal.ZERO, 6), agora)).isFalse();
        assertThat(cache.gravar(usuario, new Saldo(new BigDecimal("99.00"), BigDecimal.ZERO, 7), agora)).isFalse();

        CacheDeSaldo.SaldoEmCache emCache = cache.ler(usuario).orElseThrow();
        assertThat(emCache.versao()).isEqualTo(7);
        assertThat(emCache.disponivel()).isEqualByComparingTo("30.00");
    }

    @Test
    void cadaLancamentoPublicaSaldoAtualizadoComVersaoCrescente() {
        UUID usuario = comDisponivel("10.00");

        List<Long> versoes = publicados.todos(SaldoAtualizado.class, s -> s.usuarioId().equals(usuario)).stream()
                .map(e -> e.dados().versao()).toList();

        assertThat(versoes).containsExactly(1L, 2L);
    }

    @Test
    void usuarioInexistenteDa404() {
        assertThat(http.getForEntity("/api/v1/usuarios/" + UUID.randomUUID() + "/saldo", JsonNode.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private UUID comDisponivel(String valor) {
        return comDisponivel(valor, null);
    }

    /** A user whose available balance comes from a pending cashback released, like in production. */
    private UUID comDisponivel(String valor, String chavePix) {
        UUID usuario = chavePix == null ? novoUsuario() : UUID.fromString(http.postForObject("/api/v1/usuarios",
                Map.of("nome", "Rafael", "email", UUID.randomUUID() + "@exemplo.com", "chavePix", chavePix),
                JsonNode.class).get("id").asText());
        UUID cashback = UUID.randomUUID();
        UUID compra = UUID.randomUUID();
        Envelope<CashbackPendenteCriado> pendente = Envelope.novo(
                new CashbackPendenteCriado(cashback, compra, usuario, new BigDecimal(valor)), "servico-cashback",
                Causa.inicial(), Instant.now());
        produtor.publicar(pendente);
        produtor.publicar(Envelope.novo(new CashbackLiberado(cashback, compra, usuario, new BigDecimal(valor)),
                "servico-cashback", Causa.de(pendente), Instant.now()));
        aguardarVersao(usuario, 2);
        await().until(() -> publicados.todos(SaldoAtualizado.class, s -> s.usuarioId().equals(usuario)).size() == 2);
        return usuario;
    }

    private UUID novoUsuario() {
        return UUID.fromString(cadastrar("Rafael", null).get("id").asText());
    }

    private JsonNode cadastrar(String nome, String codigo) {
        ResponseEntity<JsonNode> resposta = http.postForEntity("/api/v1/usuarios",
                corpo(nome, UUID.randomUUID() + "@exemplo.com", codigo), JsonNode.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return resposta.getBody();
    }

    private static Map<String, String> corpo(String nome, String email, String codigo) {
        return codigo == null
                ? Map.of("nome", nome, "email", email, "chavePix", email)
                : Map.of("nome", nome, "email", email, "chavePix", email, "codigoIndicacao", codigo);
    }

    private ResponseEntity<JsonNode> sacar(UUID usuario, String valor) {
        return http.postForEntity("/api/v1/usuarios/" + usuario + "/saques", Map.of("valor", new BigDecimal(valor)),
                JsonNode.class);
    }

    private ResponseEntity<JsonNode> webhookPix(String corpo, boolean assinado) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        long agora = Instant.now().getEpochSecond();
        cabecalhos.set(AssinaturaDeWebhook.CABECALHO_TIMESTAMP, String.valueOf(agora));
        cabecalhos.set(AssinaturaDeWebhook.CABECALHO_ASSINATURA,
                AssinaturaDeWebhook.assinar(assinado ? "segredo-pix-local" : "outro-segredo", agora, corpo));
        return http.postForEntity("/api/v1/pix/webhook", new HttpEntity<>(corpo, cabecalhos), JsonNode.class);
    }

    private JsonNode saldo(UUID usuario) {
        return http.getForObject("/api/v1/usuarios/" + usuario + "/saldo", JsonNode.class);
    }

    private BigDecimal saldoDoBanco(UUID usuario) {
        return jdbc.queryForObject("""
                SELECT coalesce(sum(CASE tipo WHEN 'CASHBACK_LIBERADO' THEN valor WHEN 'BONUS_INDICACAO' THEN valor
                    WHEN 'SAQUE_ESTORNO' THEN valor WHEN 'SAQUE' THEN -valor ELSE 0 END), 0)
                FROM lancamento WHERE usuario_id = ?""", BigDecimal.class, usuario);
    }

    private void aguardarVersao(UUID usuario, int versao) {
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM lancamento WHERE usuario_id = ?", Integer.class, usuario) >= versao);
    }

    private int lancamentos(UUID usuario, String tipo) {
        return jdbc.queryForObject("SELECT count(*) FROM lancamento WHERE usuario_id = ? AND tipo = ?", Integer.class,
                usuario, tipo);
    }

    private String statusDoSaque(UUID saqueId) {
        return jdbc.queryForObject("SELECT status FROM saque WHERE id = ?", String.class, saqueId);
    }

    private static void aguardar(CountDownLatch largada) {
        try {
            largada.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
