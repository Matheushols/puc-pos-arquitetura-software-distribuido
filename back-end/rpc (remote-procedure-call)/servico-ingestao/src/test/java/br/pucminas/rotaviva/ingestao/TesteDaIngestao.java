package br.pucminas.rotaviva.ingestao;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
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

import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import br.pucminas.rotaviva.plataforma.teste.PostgisDeTeste;
import br.pucminas.rotaviva.plataforma.teste.RelogioDeTeste;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.ResumoEnvio;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.ManagedChannel;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.stub.StreamObserver;

/** Ingestao in-process (section 19.1) against PostGIS in Testcontainers, on 15/03/2027. */
@SpringBootTest(properties = {
        "rotaviva.grpc.em-processo=" + TesteDaIngestao.SERVIDOR,
        "rotaviva.ingestao.chave-cifra=" + TesteDaIngestao.CHAVE_DE_TESTE,
        "rotaviva.seguranca.tokens=token-paula=OPERADOR:paula,token-sergio=MOTORISTA:42",
        "server.port=0" })
@Import(TesteDaIngestao.RelogioDoTeste.class)
public abstract class TesteDaIngestao {

    static final String SERVIDOR = "ingestao-teste";
    static final String CHAVE_DE_TESTE = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    /** Section 16 is in Brasilia time: 06:00 in Contagem is 09:00 UTC. */
    protected static final Instant SAIDA_DE_CONTAGEM = Instant.parse("2027-03-15T06:00:00-03:00");
    protected static final RelogioDeTeste RELOGIO = new RelogioDeTeste(SAIDA_DE_CONTAGEM);
    protected static final int CAMINHAO = 1042;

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

    protected ManagedChannel canal;

    @BeforeEach
    void abrirCanalELimpar() {
        RELOGIO.definir(SAIDA_DE_CONTAGEM);
        jdbc.sql("TRUNCATE posicao").update();
        canal = InProcessChannelBuilder.forName(SERVIDOR).build();
    }

    @AfterEach
    void fecharCanal() throws InterruptedException {
        canal.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    protected TelemetriaGrpc.TelemetriaStub telemetria(Cabecalhos cabecalhos) {
        return cabecalhos.em(TelemetriaGrpc.newStub(canal));
    }

    protected TelemetriaGrpc.TelemetriaBlockingStub telemetriaSincrona(Cabecalhos cabecalhos) {
        return cabecalhos.em(TelemetriaGrpc.newBlockingStub(canal)).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    /** Opens EnviarPosicoes as the tracker of the vehicle, sends everything, half-closes and waits for the summary. */
    protected ResumoEnvio enviarComoRastreador(int veiculo, List<Posicao> lote) throws Exception {
        return enviar(Cabecalhos.daBorda("veiculo-" + veiculo), lote);
    }

    protected ResumoEnvio enviar(Cabecalhos cabecalhos, List<Posicao> lote) throws Exception {
        CompletableFuture<ResumoEnvio> resumo = new CompletableFuture<>();
        StreamObserver<Posicao> envio = telemetria(cabecalhos).enviarPosicoes(paraFuturo(resumo));
        lote.forEach(envio::onNext);
        envio.onCompleted();
        return resumo.get(10, TimeUnit.SECONDS);
    }

    protected static <T> StreamObserver<T> paraFuturo(CompletableFuture<T> futuro) {
        return new StreamObserver<>() {
            @Override
            public void onNext(T valor) {
                futuro.complete(valor);
            }

            @Override
            public void onError(Throwable erro) {
                futuro.completeExceptionally(erro);
            }

            @Override
            public void onCompleted() {
            }
        };
    }

    /** A position of the truck on the road out of Contagem, at 80 km/h. */
    protected static Posicao posicao(int veiculo, Instant instante) {
        long segundos = instante.getEpochSecond() - SAIDA_DE_CONTAGEM.getEpochSecond();
        return Posicao.newBuilder()
                .setVeiculoId(veiculo)
                .setInstanteMs(instante.toEpochMilli())
                .setLatitudeE6(-19_931_234)
                .setLongitudeE6(-44_053_210 + (int) (segundos * 212))
                .setVelocidadeKmh(80)
                .setRumoGraus(90)
                .setIgnicao(true)
                .setOdometroM(452_318_900 + (int) (segundos * 22))
                .build();
    }

    protected long posicoesGuardadas(int veiculo) {
        return jdbc.sql("SELECT count(*) FROM posicao WHERE veiculo_id = ?").param(veiculo).query(Long.class).single();
    }
}
