package br.pucminas.rotaviva.plataforma.grpc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.pucminas.rotaviva.plataforma.TelemetriaQueDescreveOChamador;
import br.pucminas.rotaviva.plataforma.erros.TradutorDeExcecoes;
import br.pucminas.rotaviva.plataforma.seguranca.InterceptorDeIdentidade;
import br.pucminas.rotaviva.plataforma.seguranca.TabelaDeTokens;
import br.pucminas.rotaviva.plataforma.teste.CertificadosDeTeste;
import br.pucminas.rotaviva.plataforma.teste.CertificadosDeTeste.Identidade;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.ChannelCredentials;
import io.grpc.Grpc;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.TlsChannelCredentials;
import io.grpc.protobuf.services.HealthStatusManager;
import io.grpc.stub.MetadataUtils;

/** Section 18: mutual TLS on a real Netty server, and who the service sees on the other side (T22). */
class TlsMutuoIT {

    @TempDir
    Path pasta;

    private CertificadosDeTeste ca;
    private ServidorGrpc servidor;
    private ManagedChannel canal;

    @BeforeEach
    void subirServidorComTlsMutuo() {
        ca = CertificadosDeTeste.em(pasta);
        Identidade doServico = ca.emitir("rotaviva-servicos", "localhost");
        PropriedadesGrpc propriedades = new PropriedadesGrpc(0, null, false,
                org.springframework.util.unit.DataSize.ofKilobytes(4), java.time.Duration.ofMinutes(30),
                java.time.Duration.ofSeconds(30), java.time.Duration.ofSeconds(30),
                new PropriedadesGrpc.Tls(true, doServico.certificado().toString(), doServico.chave().toString(),
                        ca.ca().toString()));
        servidor = new ServidorGrpc(propriedades, List.of(new TelemetriaQueDescreveOChamador()),
                List.of(new InterceptorDeIdentidade(true, List.of("rotaviva-servicos"),
                        TabelaDeTokens.ler("token-paula=OPERADOR:paula")), new TradutorDeExcecoes()),
                new HealthStatusManager());
        servidor.start();
    }

    @AfterEach
    void derrubar() throws InterruptedException {
        if (canal != null) {
            canal.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
        servidor.stop();
    }

    @Test
    void servicoComCertificadoDaCaEInterno() throws IOException {
        String descricao = consultarCom(ca.emitir("rotaviva-servicos"), new Metadata());

        assertThat(descricao).contains("interno=true", "certificado=null");
    }

    @Test
    void bordaRepassaONomeDoCertificadoDoRastreador() throws IOException {
        Metadata cabecalhos = new Metadata();
        cabecalhos.put(InterceptorDeIdentidade.CERTIFICADO_ENCAMINHADO,
                "Hash=abc;Subject=\"CN=veiculo-1042\"");
        cabecalhos.put(InterceptorDeIdentidade.AUTORIZACAO, "Bearer token-paula");

        String descricao = consultarCom(ca.emitir("rotaviva-servicos"), cabecalhos);

        assertThat(descricao).contains("interno=false", "certificado=veiculo-1042", "papel=OPERADOR",
                "sujeito=paula");
    }

    @Test
    void clienteDiretoNaoPodeFingirQueVeioDaBorda() throws IOException {
        Metadata cabecalhos = new Metadata();
        cabecalhos.put(InterceptorDeIdentidade.CERTIFICADO_ENCAMINHADO, "Subject=\"CN=veiculo-1001\"");

        String descricao = consultarCom(ca.emitir("veiculo-1042"), cabecalhos);

        assertThat(descricao).contains("interno=false", "certificado=veiculo-1042");
    }

    @Test
    void conexaoSemCertificadoDeClienteERecusadaNoTls() throws IOException {
        // T22
        ChannelCredentials soConfiaNaCa = TlsChannelCredentials.newBuilder().trustManager(ca.ca().toFile()).build();

        assertThatThrownBy(() -> consultar(soConfiaNaCa, new Metadata()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE));
    }

    @Test
    void certificadoDeOutraAutoridadeERecusado() throws IOException {
        Identidade forasteiro = CertificadosDeTeste.autoassinado(pasta, "veiculo-1042");

        assertThatThrownBy(() -> consultarCom(forasteiro, new Metadata()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE));
    }

    @Test
    void tokenDesconhecidoEUnauthenticated() {
        Metadata cabecalhos = new Metadata();
        cabecalhos.put(InterceptorDeIdentidade.AUTORIZACAO, "Bearer inventado");

        assertThatThrownBy(() -> consultarCom(ca.emitir("rotaviva-servicos"), cabecalhos))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.UNAUTHENTICATED));
    }

    private String consultarCom(Identidade cliente, Metadata cabecalhos) throws IOException {
        ChannelCredentials credenciais = TlsChannelCredentials.newBuilder()
                .keyManager(cliente.certificado().toFile(), cliente.chave().toFile())
                .trustManager(ca.ca().toFile())
                .build();
        return consultar(credenciais, cabecalhos);
    }

    private String consultar(ChannelCredentials credenciais, Metadata cabecalhos) {
        canal = Grpc.newChannelBuilder("localhost:" + servidor.porta(), credenciais).build();
        return TelemetriaGrpc.newBlockingStub(canal)
                .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(cabecalhos))
                .withDeadlineAfter(5, TimeUnit.SECONDS)
                .consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(1042).build())
                .getDescricao();
    }
}
