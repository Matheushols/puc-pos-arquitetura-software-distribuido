package br.pucminas.bloco.aplicacao;

import br.pucminas.bloco.adaptadores.entrada.cli.BlocoCli;
import br.pucminas.bloco.adaptadores.entrada.cli.ComandoDoSindico;
import br.pucminas.bloco.adaptadores.entrada.rest.VerificadorDeAssinatura;
import br.pucminas.bloco.casosdeuso.memoria.NotificadorFalso;
import br.pucminas.bloco.casosdeuso.memoria.RelogioFalso;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Base of the tests that run the whole application on PostgreSQL. Every test starts with the database freshly
 * migrated (the Ipê Amarelo building and its December expenses) and the clock on 01/01/2027 at 06:00.
 */
@SpringBootTest(classes = BlocoApplication.class)
@AutoConfigureMockMvc
@Import(InfraDeTeste.class)
@ActiveProfiles("teste")
public abstract class TesteDeIntegracao {

    protected static final String SINDICO = "token-do-sindico-de-teste";
    protected static final String ADMINISTRADORA = "token-da-administradora-de-teste";

    /** A HTTP answer: status and body. */
    protected record Resposta(int status, JsonNode corpo) {
    }

    /** A command run: exit code and what it printed. */
    protected record Execucao(int codigo, String saida, String erros) {
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected RelogioFalso relogio;
    @Autowired
    protected NotificadorFalso notificador;
    @Autowired
    protected WireMockServer provedorDeBoletos;
    @Autowired
    protected VerificadorDeAssinatura verificador;
    @Autowired
    private ApplicationContext contexto;
    @Autowired
    private Flyway flyway;

    private Map<String, String> unidades;

    @BeforeEach
    void bancoComOExemploEOReloginNoDia1() {
        flyway.clean();
        flyway.migrate();
        relogio.irPara("2027-01-01T06:00");
        notificador.limpar();
        provedorDeBoletos.resetRequests();
        unidades = null;
    }

    protected static String morador(String unidade) {
        return "token-dos-condominos-de-teste-" + unidade;
    }

    protected Resposta api(HttpMethod metodo, String caminho, String token) throws Exception {
        return api(metodo, caminho, token, null);
    }

    protected Resposta api(HttpMethod metodo, String caminho, String token, Object corpo) throws Exception {
        MockHttpServletRequestBuilder pedido = request(metodo, caminho);
        if (token != null) pedido.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (corpo != null) {
            pedido.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
        }
        return resposta(mvc.perform(pedido).andReturn().getResponse());
    }

    /** The provider's webhook, signed as the provider would sign it. */
    protected Resposta pagamento(String nossoNumero, String dia, long centavos) throws Exception {
        String corpo = json.writeValueAsString(Map.of("evento", "boleto.pago", "nosso_numero", nossoNumero,
                "pago_em", dia, "valor_centavos", centavos));
        return resposta(mvc.perform(request(HttpMethod.POST, "/webhooks/boletos")
                .header(VerificadorDeAssinatura.CABECALHO, verificador.assinar(corpo))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andReturn().getResponse());
    }

    /** {@code bloco <argumentos>}, with the síndico's token, on the same beans the API uses. */
    protected Execucao cli(String... argumentos) {
        StringWriter saida = new StringWriter();
        StringWriter erros = new StringWriter();
        CommandLine linha = new CommandLine(BlocoCli.class, new CommandLine.IFactory() {
            @Override
            public <K> K create(Class<K> tipo) throws Exception {
                return ComandoDoSindico.class.isAssignableFrom(tipo)
                        ? contexto.getAutowireCapableBeanFactory().createBean(tipo)
                        : CommandLine.defaultFactory().create(tipo);
            }
        });
        linha.setOut(new PrintWriter(saida, true));
        linha.setErr(new PrintWriter(erros, true));
        int codigo = linha.execute(argumentos);
        return new Execucao(codigo, saida.toString().replace("\r\n", "\n"), erros.toString());
    }

    protected String[] comTokenDoSindico(String... argumentos) {
        String[] resultado = new String[argumentos.length + 2];
        System.arraycopy(argumentos, 0, resultado, 0, argumentos.length);
        resultado[argumentos.length] = "--token";
        resultado[argumentos.length + 1] = SINDICO;
        return resultado;
    }

    /** "504" → the id of the unit, as the API lists it. */
    protected String unidade(String identificacao) throws Exception {
        if (unidades == null) {
            unidades = new HashMap<>();
            api(HttpMethod.GET, "/api/v1/condominios/ipe/unidades", SINDICO).corpo().get("unidades")
                    .forEach(u -> unidades.put(u.get("identificacao").asText(), u.get("id").asText()));
        }
        return unidades.get(identificacao);
    }

    private Resposta resposta(MockHttpServletResponse resposta) throws Exception {
        String corpo = resposta.getContentAsString(StandardCharsets.UTF_8);
        return new Resposta(resposta.getStatus(), corpo.isBlank() ? json.nullNode() : json.readTree(corpo));
    }
}
