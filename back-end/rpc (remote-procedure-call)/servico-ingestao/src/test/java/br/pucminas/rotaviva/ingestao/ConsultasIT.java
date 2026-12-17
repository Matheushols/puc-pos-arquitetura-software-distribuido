package br.pucminas.rotaviva.ingestao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import br.pucminas.rotaviva.ingestao.cifra.Cifrador;
import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import br.pucminas.rotaviva.telemetria.v1.EstadoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.PedidoTrajeto;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.Trajeto;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/** ConsultarVeiculo and ConsultarTrajeto, unary (RF05), and who may call them (section 18). */
class ConsultasIT extends TesteDaIngestao {

    private static final Cabecalhos PAULA = Cabecalhos.daBorda("painel-central").token("token-paula");

    @Autowired
    Cifrador cifrador;

    @Test
    void operadoraConsultaOCaminhaoDoExemplo() throws Exception {
        Posicao ultima = posicao(CAMINHAO, SAIDA_DE_CONTAGEM);
        enviarComoRastreador(CAMINHAO, List.of(ultima));

        EstadoVeiculo estado = telemetriaSincrona(PAULA).consultarVeiculo(pedido(CAMINHAO));

        assertThat(estado.getPlaca()).isEqualTo("RVV1A42");
        assertThat(estado.getMotoristaId()).isEqualTo(42);
        assertThat(estado.getUltimaPosicao().getInstanteMs()).isEqualTo(ultima.getInstanteMs());
        assertThat(estado.getUltimaPosicao().getLatitudeE6()).isEqualTo(ultima.getLatitudeE6());
        assertThat(estado.getUltimaPosicao().getOdometroM()).isEqualTo(ultima.getOdometroM());
    }

    @Test
    void rastreadorConsultaSoOProprioVeiculo() {
        EstadoVeiculo proprio = telemetriaSincrona(Cabecalhos.daBorda("veiculo-1042")).consultarVeiculo(pedido(1042));

        assertThat(proprio.getVeiculoId()).isEqualTo(1042);
        assertThatThrownBy(() -> telemetriaSincrona(Cabecalhos.daBorda("veiculo-1042")).consultarVeiculo(pedido(1043)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    @Test
    void veiculoInexistente() {
        assertThatThrownBy(() -> telemetriaSincrona(PAULA).consultarVeiculo(pedido(9_999)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND));
    }

    @Test
    void semTokenNemCertificadoDeRastreadorEUnauthenticated() {
        assertThatThrownBy(() -> telemetriaSincrona(Cabecalhos.daBorda("painel-central")).consultarVeiculo(pedido(1042)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.UNAUTHENTICATED));
    }

    @Test
    void trajetoEmOrdemDeTempo() throws Exception {
        Posicao depois = posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plusSeconds(20));
        Posicao antes = posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plusSeconds(10));
        enviarComoRastreador(CAMINHAO, List.of(depois, antes));

        Trajeto trajeto = telemetriaSincrona(PAULA).consultarTrajeto(PedidoTrajeto.newBuilder()
                .setVeiculoId(CAMINHAO)
                .setInicioMs(SAIDA_DE_CONTAGEM.toEpochMilli())
                .setFimMs(SAIDA_DE_CONTAGEM.plus(Duration.ofHours(1)).toEpochMilli())
                .build());

        assertThat(trajeto.getPosicoesList()).extracting(Posicao::getInstanteMs)
                .containsExactly(antes.getInstanteMs(), depois.getInstanteMs());
    }

    @Test
    void trajetoDeMaisDeUmDiaEInvalido() {
        PedidoTrajeto doisDias = PedidoTrajeto.newBuilder()
                .setVeiculoId(CAMINHAO)
                .setInicioMs(SAIDA_DE_CONTAGEM.toEpochMilli())
                .setFimMs(SAIDA_DE_CONTAGEM.plus(Duration.ofDays(2)).toEpochMilli())
                .build();

        assertThatThrownBy(() -> telemetriaSincrona(PAULA).consultarTrajeto(doisDias))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }

    @Test
    void nomeDoMotoristaFicaCifradoNoBanco() {
        String guardado = jdbc.sql("SELECT nome_cifrado FROM motorista WHERE id = 42").query(String.class).single();

        assertThat(guardado).doesNotContain("Sergio");
        assertThat(cifrador.decifrar(guardado)).isEqualTo("Sergio");
    }

    private static PedidoVeiculo pedido(int veiculo) {
        return PedidoVeiculo.newBuilder().setVeiculoId(veiculo).build();
    }
}
