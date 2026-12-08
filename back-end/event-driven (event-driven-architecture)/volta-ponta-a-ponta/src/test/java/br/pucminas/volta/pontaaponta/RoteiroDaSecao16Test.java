package br.pucminas.volta.pontaaponta;

import br.pucminas.volta.antifraude.AntifraudeApplication;
import br.pucminas.volta.carteira.CarteiraApplication;
import br.pucminas.volta.cashback.CashbackApplication;
import br.pucminas.volta.compras.ComprasApplication;
import br.pucminas.volta.compras.seguranca.AssinaturaDeWebhook;
import br.pucminas.volta.engajamento.EngajamentoApplication;
import br.pucminas.volta.notificacoes.NotificacoesApplication;
import br.pucminas.volta.testes.InfraVolta;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Section 16 with the six real services: Júlia's tennis shoes, the cancelled headphones, the level, the referral
 * bonus and the PIX withdrawal, with the events delivered by direct HTTP calls between the services.
 */
class RoteiroDaSecao16Test {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static final String PASSO_FIRME = "10000000-0000-4000-8000-000000000001";
    private static final String SOM_TOTAL = "10000000-0000-4000-8000-000000000002";
    private static final Duration PRAZO = Duration.ofSeconds(60);

    private static List<Servico> servicos;
    private static Servico compras;
    private static Servico carteira;
    private static Servico engajamento;
    private static Servico notificacoes;
    private static JdbcTemplate bancoDoCashback;

    @BeforeAll
    static void subirOsSeisServicos() {
        Map<String, Integer> portas = Servico.portasLivres("COMPRAS", "ANTIFRAUDE", "CASHBACK", "CARTEIRA",
                "ENGAJAMENTO", "NOTIFICACOES");
        Map<String, String> enderecos = new HashMap<>();
        portas.forEach((servico, porta) -> enderecos.put(servico + "_URL", "http://localhost:" + porta));
        compras = Servico.iniciar(INFRA, ComprasApplication.class, "servico-compras", "volta_compras", "svc_compras",
                portas.get("COMPRAS"), enderecos);
        Servico antifraude = Servico.iniciar(INFRA, AntifraudeApplication.class, "servico-antifraude",
                "volta_antifraude", "svc_antifraude", portas.get("ANTIFRAUDE"), enderecos);
        Servico cashback = Servico.iniciar(INFRA, CashbackApplication.class, "servico-cashback", "volta_cashback",
                "svc_cashback", portas.get("CASHBACK"), enderecos);
        carteira = Servico.iniciar(INFRA, CarteiraApplication.class, "servico-carteira", "volta_carteira",
                "svc_carteira", portas.get("CARTEIRA"), enderecos);
        engajamento = Servico.iniciar(INFRA, EngajamentoApplication.class, "servico-engajamento",
                "volta_engajamento", "svc_engajamento", portas.get("ENGAJAMENTO"), enderecos);
        notificacoes = Servico.iniciar(INFRA, NotificacoesApplication.class, "servico-notificacoes",
                "volta_notificacoes", "svc_notificacoes", portas.get("NOTIFICACOES"), enderecos);
        servicos = List.of(compras, antifraude, cashback, carteira, engajamento, notificacoes);
        bancoDoCashback = new JdbcTemplate(new DriverManagerDataSource(INFRA.urlDoBanco("volta_cashback"),
                "svc_cashback", InfraVolta.SENHA_SERVICOS));
    }

    @AfterAll
    static void derrubar() {
        servicos.forEach(Servico::close);
    }

    @Test
    void roteiroCompleto() {
        Valores valores = executarRoteiro();

        assertThat(valores).isEqualTo(Valores.DA_SECAO_16);
    }

    /** What section 16 promises, in the order of its timeline. */
    record Valores(String pendenteDepoisDoTenis, String pendenteDepoisDoFone, String pendenteDepoisDoCancelamento,
                   String disponivelDeJulia, String pendenteDeJulia, String nivelDeJulia, String disponivelDeRafael,
                   String disponivelDepoisDoSaque, String cashbackDe200NaPrata, String cashbackDe900NaPrata) {

        static final Valores DA_SECAO_16 = new Valores("23.99", "33.95", "23.99", "28.99", "0.00", "PRATA", "10.00",
                "0.00", "13.20", "40.00");
    }

    private Valores executarRoteiro() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        UUID rafael = cadastrar("Rafael Lima", "rafael-" + sufixo, null);
        String codigoDeRafael = carteira.http().get().uri("/api/v1/usuarios/{id}", rafael).retrieve()
                .body(JsonNode.class).get("codigoIndicacao").asText();
        UUID julia = cadastrar("Júlia Martins", "julia-" + sufixo, codigoDeRafael);
        await().atMost(PRAZO).until(() -> engajamento.http().get().uri("/api/v1/usuarios/{id}/nivel", julia)
                .retrieve().toEntity(JsonNode.class).getStatusCode().is2xxSuccessful());

        String tenis = "PF-" + sufixo;
        String fone = "ST-" + sufixo;
        webhook(PASSO_FIRME, "segredo-passo-firme-local", Map.of("tipo", "COMPRA_FEITA", "pedido", tenis,
                "usuarioId", julia.toString(), "valor", new BigDecimal("399.90")));
        String pendenteDepoisDoTenis = aguardarSaldo(julia, "pendente", "23.99");

        webhook(SOM_TOTAL, "segredo-som-total-local", Map.of("tipo", "COMPRA_FEITA", "pedido", fone,
                "usuarioId", julia.toString(), "valor", new BigDecimal("249.00")));
        String pendenteDepoisDoFone = aguardarSaldo(julia, "pendente", "33.95");

        webhook(SOM_TOTAL, "segredo-som-total-local", Map.of("tipo", "CANCELADA", "pedido", fone,
                "motivo", "Devolução"));
        String pendenteDepoisDoCancelamento = aguardarSaldo(julia, "pendente", "23.99");

        webhook(PASSO_FIRME, "segredo-passo-firme-local", Map.of("tipo", "CONFIRMADA", "pedido", tenis));
        String disponivelDeJulia = aguardarSaldo(julia, "disponivel", "28.99");
        String pendenteDeJulia = valor(saldo(julia), "pendente");
        String nivelDeJulia = aguardar(() -> engajamento.http().get().uri("/api/v1/usuarios/{id}/nivel", julia)
                .retrieve().body(JsonNode.class).get("nivel").asText(), "PRATA");
        String disponivelDeRafael = aguardarSaldo(rafael, "disponivel", "10.00");

        ResponseEntity<JsonNode> saque = carteira.http().post().uri("/api/v1/usuarios/{id}/saques", julia)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("valor", new BigDecimal("28.99")))
                .retrieve().toEntity(JsonNode.class);
        assertThat(saque.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        aguardar(() -> carteira.http().get().uri("/api/v1/usuarios/{id}/saques", julia).retrieve()
                .body(JsonNode.class).get(0).get("status").asText(), "PAGO");
        String disponivelDepoisDoSaque = valor(saldo(julia), "disponivel");

        // RN05: the new level only counts once Cashback has its local copy of it.
        await().atMost(PRAZO).until(() -> bancoDoCashback.queryForList(
                "SELECT multiplicador FROM nivel_local WHERE usuario_id = ?", BigDecimal.class, julia).size() == 1);
        webhook(PASSO_FIRME, "segredo-passo-firme-local", Map.of("tipo", "COMPRA_FEITA", "pedido", tenis + "-2",
                "usuarioId", julia.toString(), "valor", new BigDecimal("200.00")));
        webhook(PASSO_FIRME, "segredo-passo-firme-local", Map.of("tipo", "COMPRA_FEITA", "pedido", tenis + "-3",
                "usuarioId", julia.toString(), "valor", new BigDecimal("900.00")));
        aguardarSaldo(julia, "pendente", "53.20");
        JsonNode creditos = compras.http().get().uri("/api/v1/usuarios/{id}/compras", julia).retrieve()
                .body(JsonNode.class);
        assertThat(creditos).hasSize(4);

        await().atMost(PRAZO).until(() -> notificacoes.http().get().uri("/api/v1/usuarios/{id}/notificacoes", julia)
                .retrieve().body(JsonNode.class).findValuesAsText("mensagem")
                .containsAll(List.of("Seu cashback de R$ 23,99 foi liberado.", "Você subiu para Prata!",
                        "Bônus de indicação: R$ 5,00")));

        return new Valores(pendenteDepoisDoTenis, pendenteDepoisDoFone, pendenteDepoisDoCancelamento,
                disponivelDeJulia, pendenteDeJulia, nivelDeJulia, disponivelDeRafael, disponivelDepoisDoSaque,
                cashbackDe(julia, "200.00"), cashbackDe(julia, "900.00"));
    }

    private String cashbackDe(UUID usuario, String valorDaCompra) {
        return bancoDoCashback.queryForObject("SELECT valor FROM credito_cashback WHERE usuario_id = ? AND valor_compra = ?",
                BigDecimal.class, usuario, new BigDecimal(valorDaCompra)).toPlainString();
    }

    private UUID cadastrar(String nome, String apelido, String codigo) {
        Map<String, String> corpo = codigo == null
                ? Map.of("nome", nome, "email", apelido + "@exemplo.com", "chavePix", apelido + "@exemplo.com")
                : Map.of("nome", nome, "email", apelido + "@exemplo.com", "chavePix", apelido + "@exemplo.com",
                "codigoIndicacao", codigo);
        ResponseEntity<JsonNode> resposta = carteira.http().post().uri("/api/v1/usuarios")
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().toEntity(JsonNode.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(resposta.getBody().get("id").asText());
    }

    private void webhook(String loja, String segredo, Map<String, Object> aviso) {
        String corpo;
        try {
            corpo = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(aviso);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        long agora = Instant.now().getEpochSecond();
        ResponseEntity<JsonNode> resposta = compras.http().post().uri("/api/v1/lojas/{id}/webhook", loja)
                .contentType(MediaType.APPLICATION_JSON)
                .header(AssinaturaDeWebhook.CABECALHO_TIMESTAMP, String.valueOf(agora))
                .header(AssinaturaDeWebhook.CABECALHO_ASSINATURA, AssinaturaDeWebhook.assinar(segredo, agora, corpo))
                .body(corpo).retrieve().toEntity(JsonNode.class);
        assertThat(resposta.getStatusCode()).as(corpo).isEqualTo(HttpStatus.ACCEPTED);
    }

    private JsonNode saldo(UUID usuario) {
        return carteira.http().get().uri("/api/v1/usuarios/{id}/saldo", usuario).retrieve().body(JsonNode.class);
    }

    private String aguardarSaldo(UUID usuario, String campo, String esperado) {
        return aguardar(() -> valor(saldo(usuario), campo), esperado);
    }

    /** Waits for the expected value, but returns what was last seen, so a wrong value shows up in the comparison. */
    private static String aguardar(Supplier<String> leitura, String esperado) {
        try {
            await().atMost(PRAZO).pollInterval(Duration.ofMillis(200)).until(() -> esperado.equals(leitura.get()));
        } catch (org.awaitility.core.ConditionTimeoutException expirou) {
            // the comparison below reports the value that was really there
        }
        return leitura.get();
    }

    private static String valor(JsonNode saldo, String campo) {
        return saldo.get(campo).decimalValue().setScale(2).toPlainString();
    }
}
