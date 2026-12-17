package br.pucminas.rotaviva.monitoramento;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import br.pucminas.rotaviva.monitoramento.avaliacao.ProcessadorDePosicoes;
import br.pucminas.rotaviva.monitoramento.v1.AlertasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.CercasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import br.pucminas.rotaviva.plataforma.teste.PostgisDeTeste;
import br.pucminas.rotaviva.plataforma.teste.RelogioDeTeste;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import io.grpc.ManagedChannel;
import io.grpc.inprocess.InProcessChannelBuilder;

/** Monitoramento in-process, with a fake Ingestao and PostGIS in Testcontainers (section 19.1). */
@SpringBootTest(properties = {
        "rotaviva.grpc.em-processo=" + TesteDoMonitoramento.SERVIDOR,
        "rotaviva.monitoramento.ingestao-alvo=in-process:" + IngestaoFalsa.NOME,
        "rotaviva.monitoramento.assinar-frota=false",
        "rotaviva.seguranca.tokens=token-paula=OPERADOR:paula,token-gestor=GESTOR:gestor,token-sergio=MOTORISTA:42",
        "server.port=0" })
@Import(TesteDoMonitoramento.RelogioDoTeste.class)
public abstract class TesteDoMonitoramento {

    static final String SERVIDOR = "monitoramento-teste";
    protected static final IngestaoFalsa INGESTAO = IngestaoFalsa.subir();
    protected static final RelogioDeTeste RELOGIO = new RelogioDeTeste(Instant.parse("2027-03-15T06:00:00-03:00"));
    protected static final int CAMINHAO = 1042;
    protected static final long SERGIO = 42;
    protected static final Cabecalhos PAULA = Cabecalhos.daBorda("painel-central").token("token-paula");
    protected static final Cabecalhos GESTOR = Cabecalhos.daBorda("painel-central").token("token-gestor");

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry propriedades) {
        PostgisDeTeste.registrar(propriedades);
    }

    @TestConfiguration
    static class RelogioDoTeste {
        @Bean
        @Primary
        Clock relogioDoTeste() {
            return RELOGIO;
        }
    }

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected ProcessadorDePosicoes processador;

    protected ManagedChannel canal;

    @BeforeEach
    void limpar() {
        INGESTAO.reiniciar();
        jdbc.sql("TRUNCATE alerta, passagem_base, jornada_dia, jornada_estado, avaliacao_veiculo").update();
        jdbc.sql("UPDATE cursor_frota SET desde_ms = 0").update();
        jdbc.sql("DELETE FROM cerca_rota WHERE criada_por <> 'gestor' OR nome LIKE 'Teste%'").update();
        jdbc.sql("DELETE FROM cerca_area WHERE nome LIKE 'Teste%'").update();
        jdbc.sql("UPDATE cerca_rota SET ativa = true").update();
        canal = InProcessChannelBuilder.forName(SERVIDOR).build();
    }

    @AfterEach
    void fecharCanal() throws InterruptedException {
        canal.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    protected CercasGrpc.CercasBlockingStub cercas(Cabecalhos cabecalhos) {
        return cabecalhos.em(CercasGrpc.newBlockingStub(canal)).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    protected AlertasGrpc.AlertasStub alertasAssincrono(Cabecalhos cabecalhos) {
        return cabecalhos.em(AlertasGrpc.newStub(canal));
    }

    protected AlertasGrpc.AlertasBlockingStub alertas(Cabecalhos cabecalhos) {
        return cabecalhos.em(AlertasGrpc.newBlockingStub(canal)).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    /** Evaluates the position as if it had come through AcompanharFrota, received at the current clock. */
    protected void avaliar(Posicao posicao) {
        processador.processar(posicao.toBuilder().setRecebidaMs(RELOGIO.millis()).build(),
                INGESTAO.motoristas.getOrDefault(posicao.getVeiculoId(), 0L));
    }

    protected List<StatusAlerta> statusDosAlertas(TipoAlerta tipo) {
        return jdbc.sql("SELECT status FROM alerta WHERE tipo = ? ORDER BY instante").param(tipo.name())
                .query(String.class).list().stream().map(StatusAlerta::valueOf).toList();
    }

    protected List<String> descricoes(TipoAlerta tipo) {
        return jdbc.sql("SELECT descricao FROM alerta WHERE tipo = ? ORDER BY instante").param(tipo.name())
                .query(String.class).list();
    }

    protected static Posicao posicao(int veiculo, Instant instante, Ponto ponto, int velocidadeKmh) {
        return Posicao.newBuilder()
                .setVeiculoId(veiculo)
                .setInstanteMs(instante.toEpochMilli())
                .setLatitudeE6(ponto.latitudeE6())
                .setLongitudeE6(ponto.longitudeE6())
                .setVelocidadeKmh(velocidadeKmh)
                .setRumoGraus(90)
                .setIgnicao(true)
                .build();
    }

    /** A point at a given distance north of the middle of the route segment from Manhuacu to Ibatiba (on the geodesic). */
    protected Ponto aoNorteDaRota(double metros) {
        return jdbc.sql("""
                WITH trecho AS (
                    SELECT ST_MakeLine(ST_MakePoint(-42.0336, -20.2578), ST_MakePoint(-41.5104, -20.2343))::geography AS g),
                meio AS (
                    SELECT ST_LineInterpolatePoint(g, 0.5) AS m, ST_EndPoint(g::geometry)::geography AS fim FROM trecho),
                ponto AS (
                    SELECT ST_Project(m, ?, ST_Azimuth(m, fim) - pi() / 2)::geometry AS p FROM meio)
                SELECT round(ST_Y(p) * 1000000) AS lat, round(ST_X(p) * 1000000) AS lon FROM ponto""")
                .param(metros)
                .query((linha, n) -> new Ponto(linha.getInt("lat"), linha.getInt("lon"))).single();
    }

    protected double distanciaDaRota(Ponto ponto) {
        return jdbc.sql("SELECT ST_Distance(trajeto, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography)"
                + " FROM cerca_rota WHERE veiculo_id = 1042 AND ativa")
                .params(ponto.longitudeE6() / 1e6, ponto.latitudeE6() / 1e6).query(Double.class).single();
    }

    public record Ponto(int latitudeE6, int longitudeE6) {
        /** Manhuacu, a vertex of the planned route: distance zero. */
        public static final Ponto MANHUACU = new Ponto(-20_257_800, -42_033_600);
    }
}
