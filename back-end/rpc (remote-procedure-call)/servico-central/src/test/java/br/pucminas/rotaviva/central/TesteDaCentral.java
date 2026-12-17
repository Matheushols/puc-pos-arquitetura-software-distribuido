package br.pucminas.rotaviva.central;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.awaitility.Awaitility;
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

import br.pucminas.rotaviva.central.canal.EntregaDeOrdens;
import br.pucminas.rotaviva.central.canal.SessoesMotoristas;
import br.pucminas.rotaviva.central.v1.CentralGrpc;
import br.pucminas.rotaviva.central.v1.Identificacao;
import br.pucminas.rotaviva.central.v1.MensagemCentral;
import br.pucminas.rotaviva.central.v1.MensagemMotorista;
import br.pucminas.rotaviva.central.v1.NovaOrdem;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.central.v1.TipoOrdem;
import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import br.pucminas.rotaviva.plataforma.teste.PostgisDeTeste;
import br.pucminas.rotaviva.plataforma.teste.RelogioDeTeste;
import io.grpc.ManagedChannel;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.stub.StreamObserver;

/** Central in-process, with a fake Monitoramento and PostgreSQL in Testcontainers (section 19.1). */
@SpringBootTest(properties = {
        "rotaviva.grpc.em-processo=" + TesteDaCentral.SERVIDOR,
        "rotaviva.central.monitoramento-alvo=in-process:" + MonitoramentoFalso.NOME,
        "rotaviva.central.agendar-reenvio=false",
        "rotaviva.seguranca.tokens=token-paula=OPERADOR:paula,token-gestor=GESTOR:gestor,"
                + "token-sergio=MOTORISTA:42,token-motorista-7=MOTORISTA:7",
        "server.port=0" })
@Import(TesteDaCentral.RelogioDoTeste.class)
public abstract class TesteDaCentral {

    static final String SERVIDOR = "central-teste";
    protected static final MonitoramentoFalso MONITORAMENTO = MonitoramentoFalso.subir();
    protected static final RelogioDeTeste RELOGIO = new RelogioDeTeste(Instant.parse("2027-03-15T11:25:00-03:00"));
    protected static final int CAMINHAO = 1042;
    protected static final long SERGIO = 42;
    protected static final Cabecalhos PAULA = Cabecalhos.daBorda("painel-central").token("token-paula");
    protected static final Cabecalhos APP_DO_SERGIO = Cabecalhos.daBorda("app-motorista").token("token-sergio");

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
    protected EntregaDeOrdens entrega;
    @Autowired
    protected SessoesMotoristas sessoes;

    protected ManagedChannel canal;

    @BeforeEach
    void limpar() {
        MONITORAMENTO.reiniciar();
        RELOGIO.definir(Instant.parse("2027-03-15T11:25:00-03:00"));
        jdbc.sql("TRUNCATE ordem, pausa_informada").update();
        canal = InProcessChannelBuilder.forName(SERVIDOR).build();
    }

    @AfterEach
    void fecharCanal() throws InterruptedException {
        canal.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(() -> sessoes.doMotorista(SERGIO).isEmpty());
    }

    protected CentralGrpc.CentralBlockingStub central(Cabecalhos cabecalhos) {
        return cabecalhos.em(CentralGrpc.newBlockingStub(canal)).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    protected CentralGrpc.CentralStub centralAssincrona(Cabecalhos cabecalhos) {
        return cabecalhos.em(CentralGrpc.newStub(canal));
    }

    /** The app opens the channel and identifies the truck; returns what it will send next and what it gets. */
    protected App abrirApp() {
        ColetorDeFluxo<MensagemCentral> recebidas = new ColetorDeFluxo<>();
        StreamObserver<MensagemMotorista> envio = centralAssincrona(APP_DO_SERGIO).canal(recebidas);
        envio.onNext(MensagemMotorista.newBuilder()
                .setIdentificacao(Identificacao.newBuilder().setVeiculoId(CAMINHAO)).build());
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(() -> sessoes.doMotorista(SERGIO).isPresent());
        return new App(envio, recebidas);
    }

    protected Ordem ordem(String instrucao) {
        return central(PAULA).enviarOrdem(NovaOrdem.newBuilder().setMotoristaId(SERGIO)
                .setTipo(TipoOrdem.PARAR_PARA_PAUSA).setInstrucao(instrucao).build());
    }

    protected String statusNoBanco(String ordemId) {
        return jdbc.sql("SELECT status FROM ordem WHERE id = ?::uuid").param(ordemId).query(String.class).single();
    }

    protected record App(StreamObserver<MensagemMotorista> envio, ColetorDeFluxo<MensagemCentral> recebidas) {

        void enviar(MensagemMotorista mensagem) {
            envio.onNext(mensagem);
        }

        List<Ordem> ordens(int quantidade) {
            Awaitility.await().atMost(5, TimeUnit.SECONDS)
                    .until(() -> recebidas.recebidas.stream().filter(MensagemCentral::hasOrdem).count() >= quantidade);
            return recebidas.recebidas.stream().filter(MensagemCentral::hasOrdem).map(MensagemCentral::getOrdem).toList();
        }

        void fechar() {
            envio.onCompleted();
        }
    }
}
