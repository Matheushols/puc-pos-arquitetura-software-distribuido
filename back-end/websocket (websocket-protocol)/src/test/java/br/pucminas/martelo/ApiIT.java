package br.pucminas.martelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.martelo.aplicacao.AnonimizarCompradores;
import br.pucminas.martelo.persistencia.Cifrador;
import br.pucminas.martelo.teste.ClienteDeTeste;
import br.pucminas.martelo.teste.InstanciaDeTeste;
import br.pucminas.martelo.teste.Pregao;
import br.pucminas.martelo.teste.RelogioDeTeste;

/** REST: registration, approval, tickets, results, and who may see what. */
class ApiIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final InstanciaDeTeste instancia = InstanciaDeTeste.permanente(1);
    private final UUID usuario = UUID.randomUUID();
    private final String comprador = usuario + "~comprador~Beatriz";
    private final String operador = UUID.randomUUID() + "~operador~Olga";
    private final String leiloeiro = UUID.randomUUID() + "~leiloeiro~Lauro";

    @AfterEach
    void soltarORelogio() {
        RelogioDeTeste.UNICO.soltar();
    }

    @Test
    void doCadastroAoArremate() throws Exception {
        String leilao = chamar("POST", "/api/leiloes", operador,
                "{\"nome\":\"Nelore\",\"inicio\":\"2027-03-13T23:00:00Z\"}", 201).path("codigo").asText();
        String lote = """
                {"numero":14,"descricao":"30 novilhas","quantidadeCabecas":30,"lanceInicial":"2800.00",
                 "incremento":"50.00"}""";
        chamar("POST", "/api/leiloes/" + leilao + "/lotes", operador, lote, 201);
        assertThat(chamar("POST", "/api/leiloes/" + leilao + "/lotes", operador, lote, 409).path("codigo").asText())
                .isEqualTo("LOTE_JA_CADASTRADO");

        String pedido = "{\"documento\":\"22222222222\",\"cidadeUf\":\"Goiânia/GO\"}";
        JsonNode solicitada = chamar("POST", "/api/leiloes/" + leilao + "/habilitacoes", comprador, pedido, 201);
        assertThat(solicitada.path("status").asText()).isEqualTo("SOLICITADA");
        String aprovacao = "/api/leiloes/" + leilao + "/habilitacoes/" + solicitada.path("compradorId").asText()
                + "/aprovacao";
        chamar("PUT", aprovacao, comprador, "{\"limiteCredito\":\"120000.00\"}", 403);
        chamar("PUT", aprovacao, operador, "{\"limiteCredito\":\"120000.00\"}", 200);

        String tiquete = chamar("POST", "/api/tiquetes-ws", comprador, "", 200).path("ticket").asText();
        try (ClienteDeTeste beatriz = ClienteDeTeste.comTiquete(instancia, tiquete).entrar(leilao);
             ClienteDeTeste martelo = ClienteDeTeste.conectar(instancia, UUID.randomUUID(), "leiloeiro")
                     .entrar(leilao)) {
            martelo.comandar("ABRIR_LOTE", leilao, 14);
            beatriz.proxima("LOTE_ABERTO");
            beatriz.lancar(leilao, 14, "2800.00", "b-1");
            beatriz.proxima("LANCE_ACEITO");
            martelo.comandar("ENCERRAR_LOTE", leilao, 14);
            beatriz.proxima("ARREMATE");
        }

        JsonNode publico = chamar("GET", "/api/leiloes/" + leilao, null, null, 200).at("/lotes/0");
        assertThat(publico.path("status").asText()).isEqualTo("ARREMATADO");
        assertThat(publico.path("totalLote").asText()).isEqualTo("84000.00");
        assertThat(publico.toString()).doesNotContain("comissao", "22222222222");
        assertThat(chamar("GET", "/api/leiloes/" + leilao + "/arremates", leiloeiro, null, 200)
                .at("/0/totalComprador").asText()).isEqualTo("88200.00");
        assertThat(chamar("GET", "/api/leiloes/" + leilao + "/habilitacoes/minha", comprador, null, 200)
                .path("disponivel").asText()).isEqualTo("31800.00");
        assertThat(chamar("GET", "/api/leiloes/" + leilao + "/lotes/14/eventos?depoisDe=1", null, null, 200))
                .hasSize(2);
        assertThat(chamar("GET", "/api/leiloes/" + leilao + "/lotes/14/lances", operador, null, 200)
                .at("/0/idCliente").asText()).isEqualTo("b-1");
    }

    @Test
    void documentoTrocadoDepoisDaAprovacaoVoltaParaAnalise() throws Exception {
        Pregao pregao = new Pregao(instancia).abrir();
        Pregao outro = new Pregao(instancia);
        pregao.habilitar(usuario, "Beatriz", "Uberaba/MG", "120000.00");
        outro.habilitar(usuario, "Beatriz", "Uberaba/MG", "120000.00");
        String habilitacoes = "/api/leiloes/" + pregao.leilao + "/habilitacoes";
        String mesmo = "{\"documento\":\"12345678901\",\"cidadeUf\":\"Goiânia/GO\"}";
        assertThat(chamar("POST", habilitacoes, comprador, mesmo, 201).path("status").asText())
                .isEqualTo("APROVADA");

        JsonNode trocada = chamar("POST", habilitacoes, comprador, mesmo.replace("12345678901", "22222222222"), 201);

        assertThat(trocada.path("status").asText()).isEqualTo("SOLICITADA");
        assertThat(chamar("GET", "/api/leiloes/" + outro.leilao + "/habilitacoes/minha", comprador, null, 200)
                .path("status").asText()).isEqualTo("SOLICITADA");
        try (ClienteDeTeste cliente = pregao.conectar(instancia, usuario)) {
            cliente.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "b-1");
            assertThat(cliente.proxima("ERRO").at("/dados/codigo").asText()).isEqualTo("NAO_HABILITADO");
        }
        chamar("PUT", habilitacoes + "/" + trocada.path("compradorId").asText() + "/aprovacao", operador,
                "{\"limiteCredito\":\"120000.00\"}", 200);
    }

    @Test
    void quemNaoPode() throws Exception {
        String leilao = new Pregao(instancia).leilao;

        chamar("POST", "/api/tiquetes-ws", null, "", 401);
        chamar("POST", "/api/leiloes", comprador, "{}", 403);
        chamar("GET", "/api/leiloes/" + leilao + "/lotes/14/lances", comprador, null, 403);
        chamar("GET", "/api/leiloes/" + leilao + "/arremates", null, null, 401);
        chamar("GET", "/api/leiloes/" + leilao + "/habilitacoes", comprador, null, 403);
        chamar("GET", "/api/leiloes/le_naoexiste", null, null, 404);
        chamar("POST", "/api/leiloes/" + leilao + "/habilitacoes", comprador,
                "{\"documento\":\"abc\",\"cidadeUf\":\"x\"}", 400);
    }

    @Test
    void documentoFicaCifradoEDepoisDaGuardaEhAnonimizado() {
        Pregao pregao = new Pregao(instancia).abrir();
        UUID antiga = pregao.comprador("Beatriz Prado");
        String cifrado = instancia.jdbc().sql("SELECT documento_cifrado FROM comprador WHERE usuario_keycloak = :u")
                .param("u", antiga).query(String.class).single();
        assertThat(cifrado).doesNotContain("12345678901");
        assertThat(instancia.bean(Cifrador.class).decifrar(cifrado)).isEqualTo("12345678901");
        try (ClienteDeTeste cliente = pregao.conectar(instancia, antiga)) {
            cliente.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "b-1");
            cliente.proxima("LANCE_ACEITO");
        }

        RelogioDeTeste.UNICO.parar(Instant.parse("2027-03-13T23:00:00Z").plus(5 * 366, ChronoUnit.DAYS));
        instancia.bean(AnonimizarCompradores.class).executar();

        assertThat(pregao.lances("true")).isEqualTo(1);
        assertThat(pregao.contar("JOIN evento_lote e ON e.lote_id = l.id WHERE (e.dados::text LIKE '%Beatriz%' "
                + "OR e.destinatario IS NOT NULL)")).isZero();
        assertThat(instancia.jdbc().sql("SELECT count(*) FROM comprador WHERE usuario_keycloak = :u")
                .param("u", antiga).query(Long.class).single()).isZero();
    }

    private JsonNode chamar(String metodo, String caminho, String token, String corpo, int esperado)
            throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(
                URI.create("http://localhost:" + instancia.porta() + caminho))
                .method(metodo, corpo == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(corpo))
                .header("content-type", "application/json");
        if (token != null) {
            pedido.header("authorization", "Bearer " + token);
        }
        HttpResponse<String> resposta = HTTP.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(esperado);
        return resposta.body().isBlank() ? JSON.createObjectNode() : JSON.readTree(resposta.body());
    }
}
