package br.pucminas.hospeda;

import br.pucminas.hospeda.plataforma.relogio.RelogioAjustavel;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Base of the tests that run the whole API over HTTP on PostgreSQL. Every test starts with the database of the
 * example (section 17.1), freshly migrated, and the clock frozen on Monday 2027-05-10 at 14:00 in Tiradentes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(InfraDeTeste.class)
@ActiveProfiles("teste")
public abstract class TesteDeIntegracao {

    public static final ZoneId TIRADENTES = ZoneId.of("America/Sao_Paulo");
    public static final String POUSADA = "pousada-serra-sao-jose";

    @LocalServerPort
    protected int porta;

    @Autowired
    protected RelogioAjustavel relogio;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected AvisoFalso avisos;

    @Autowired
    protected WireMockServer parceiroWebhook;

    @Autowired
    private Flyway flyway;

    protected ClienteDaApi viajeMinas;
    protected ClienteDaApi reservaJa;
    protected ClienteDaApi rotaTurismo;
    protected ClienteDaApi pousada;
    protected ClienteDaApi operacao;
    protected ClienteDaApi anonimo;

    @BeforeEach
    void exemploDoComeco() {
        flyway.clean();
        flyway.migrate();
        irPara("2027-05-10T14:00");
        avisos.limpar();
        parceiroWebhook.resetAll();
        viajeMinas = new ClienteDaApi(porta, "viaje-minas");
        reservaJa = new ClienteDaApi(porta, "reserva-ja");
        rotaTurismo = new ClienteDaApi(porta, "rota-turismo");
        pousada = new ClienteDaApi(porta, "pousada-serra");
        operacao = new ClienteDaApi(porta, "operacao");
        anonimo = new ClienteDaApi(porta, null);
    }

    /** "2027-05-10T14:00" in Tiradentes. */
    public static Instant em(String dataHoraLocal) {
        return LocalDateTime.parse(dataHoraLocal).atZone(TIRADENTES).toInstant();
    }

    protected void irPara(String dataHoraLocal) {
        relogio.congelarEm(em(dataHoraLocal));
    }

    protected static String pedidoDeReserva(String tipo, String chegada, String saida) {
        return """
                {"hotelId": "%s", "tipo": "%s", "chegada": "%s", "saida": "%s", "adultos": 2,
                 "hospede": {"nome": "Ana Prado", "email": "ana.prado@exemplo.com", "telefone": "+55 31 99999-0000",
                             "chegadaPrevista": "15:00"}}""".formatted(POUSADA, tipo, chegada, saida);
    }

    protected String reservar(ClienteDaApi parceiro, String tipo, String chegada, String saida) {
        ClienteDaApi.Resposta resposta = parceiro.postIdempotente("/v1/reservas", pedidoDeReserva(tipo, chegada, saida));
        if (resposta.status() != 201) {
            throw new AssertionError("Reserva não criada: " + resposta.status() + " " + resposta.corpo());
        }
        return resposta.json().path("codigo").asText();
    }

    protected int vendidos(String tipo, String noite) {
        return jdbc.sql("SELECT vendidos FROM inventario WHERE hotel_id = ? AND tipo = ? AND noite = CAST(? AS date)")
                .params(POUSADA, tipo, noite).query(Integer.class).single();
    }
}
