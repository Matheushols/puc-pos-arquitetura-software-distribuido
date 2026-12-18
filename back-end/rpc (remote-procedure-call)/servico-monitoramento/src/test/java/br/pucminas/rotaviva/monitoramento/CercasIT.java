package br.pucminas.rotaviva.monitoramento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

import com.google.rpc.BadRequest;

import br.pucminas.rotaviva.monitoramento.v1.Area;
import br.pucminas.rotaviva.monitoramento.v1.Cerca;
import br.pucminas.rotaviva.monitoramento.v1.Coordenada;
import br.pucminas.rotaviva.monitoramento.v1.Corredor;
import br.pucminas.rotaviva.monitoramento.v1.NovaCerca;
import br.pucminas.rotaviva.monitoramento.v1.PedidoListagem;
import br.pucminas.rotaviva.monitoramento.v1.PedidoRemocao;
import br.pucminas.rotaviva.monitoramento.v1.TipoArea;
import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;

/** Cercas, unary (RF06), deadlines (section 10.1) and errors (section 17). */
class CercasIT extends TesteDoMonitoramento {

    private static final List<Coordenada> TRIANGULO = List.of(
            coordenada(-19.90, -44.00), coordenada(-19.90, -43.98), coordenada(-19.88, -43.99));

    @Test
    void gestorCriaAreaDeRiscoEElaApareceNaLista() {
        Cerca criada = cercas(GESTOR).criarCerca(area("Teste risco", TipoArea.RISCO, TRIANGULO));

        assertThat(criada.getId()).isNotBlank();
        assertThat(criada.getArea().getVerticesList()).hasSize(4).first().isEqualTo(TRIANGULO.getFirst());
        assertThat(cercas(PAULA).listarCercas(PedidoListagem.getDefaultInstance()).getCercasList())
                .extracting(Cerca::getNome).contains("Teste risco", "Contagem-Vitoria (BR-381/BR-262)");
    }

    @Test
    void poligonoQueSeCruzaEInvalido() {
        List<Coordenada> gravataBorboleta = List.of(coordenada(-19.90, -44.00), coordenada(-19.88, -43.98),
                coordenada(-19.90, -43.98), coordenada(-19.88, -44.00));

        assertThatThrownBy(() -> cercas(GESTOR).criarCerca(area("Teste borboleta", TipoArea.RISCO, gravataBorboleta)))
                .isInstanceOfSatisfying(StatusRuntimeException.class, erro -> {
                    assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(campo(erro)).isEqualTo("area.vertices");
                });
    }

    @Test
    void nomeRepetidoJaExiste() {
        cercas(GESTOR).criarCerca(area("Teste repetida", TipoArea.BASE, TRIANGULO));

        assertThatThrownBy(() -> cercas(GESTOR).criarCerca(area("Teste repetida", TipoArea.RISCO, TRIANGULO)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.ALREADY_EXISTS));
    }

    @Test
    void nomeDeCercaRemovidaPodeSerReusado() {
        Cerca antiga = cercas(GESTOR).criarCerca(area("Teste reuso", TipoArea.RISCO, TRIANGULO));
        cercas(GESTOR).removerCerca(PedidoRemocao.newBuilder().setId(antiga.getId()).build());

        Cerca nova = cercas(GESTOR).criarCerca(area("Teste reuso", TipoArea.RISCO, TRIANGULO));

        assertThat(nova.getId()).isNotEqualTo(antiga.getId());
        assertThat(nova.getAtiva()).isTrue();
    }

    @Test
    void corredorDeVeiculoInexistente() {
        assertThatThrownBy(() -> cercas(GESTOR).criarCerca(corredor("Teste fantasma", 7_777)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND));
    }

    @Test
    void corredorComUmPontoSo() {
        NovaCerca umPonto = NovaCerca.newBuilder().setNome("Teste ponto")
                .setCorredor(Corredor.newBuilder().setVeiculoId(1001).addTrajeto(TRIANGULO.getFirst())).build();

        assertThatThrownBy(() -> cercas(GESTOR).criarCerca(umPonto))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(campo(erro)).isEqualTo("corredor.trajeto"));
    }

    @Test
    void corredorUsaMilMetrosQuandoNaoInformado() {
        Cerca criada = cercas(GESTOR).criarCerca(corredor("Teste rota 1001", 1001));

        assertThat(criada.getCorredor().getMetadeLarguraM()).isEqualTo(1_000);
    }

    @Test
    void prazoVencidoCancelaOTrabalhoNoServidor() {
        // T18: CriarCerca with 2 s; Monitoramento waits on a slow Ingestao. The deadline goes with the inner
        // call, which is cancelled when it expires, and nothing is saved.
        INGESTAO.demoraNaConsulta = Duration.ofSeconds(3);

        assertThatThrownBy(() -> cercas(GESTOR).withDeadlineAfter(2, TimeUnit.SECONDS)
                .criarCerca(corredor("Teste lenta", 1001)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED));

        Awaitility.await().atMost(5, TimeUnit.SECONDS).untilTrue(INGESTAO.consultaCancelada);
        Awaitility.await().pollDelay(Duration.ofMillis(1_500)).atMost(5, TimeUnit.SECONDS)
                .until(() -> jdbc.sql("SELECT count(*) FROM cerca_rota WHERE nome = 'Teste lenta'")
                        .query(Long.class).single() == 0);
    }

    @Test
    void naoRemoveARotaDeUmaViagemEmAndamento() {
        RELOGIO.definir(Instant.parse("2027-03-15T10:00:00-03:00"));
        avaliar(posicao(CAMINHAO, RELOGIO.instant().minusSeconds(10), Ponto.MANHUACU, 80));
        String rota = cercas(PAULA).listarCercas(PedidoListagem.newBuilder().setVeiculoId(CAMINHAO).build())
                .getCercas(0).getId();

        assertThatThrownBy(() -> cercas(GESTOR).removerCerca(PedidoRemocao.newBuilder().setId(rota).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION));

        RELOGIO.avancar(Duration.ofHours(1));
        cercas(GESTOR).removerCerca(PedidoRemocao.newBuilder().setId(rota).build());
        assertThat(cercas(PAULA).listarCercas(PedidoListagem.newBuilder().setVeiculoId(CAMINHAO).build())
                .getCercasList()).isEmpty();
    }

    @Test
    void motoristaNaoCriaCercas() {
        assertThatThrownBy(() -> cercas(Cabecalhos.daBorda("app").token("token-sergio"))
                .criarCerca(area("Teste do motorista", TipoArea.BASE, TRIANGULO)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    @Test
    void operadorConsultaMasNaoAlteraCercas() {
        assertThat(cercas(PAULA).listarCercas(PedidoListagem.getDefaultInstance()).getCercasList()).isNotEmpty();
        String qualquer = UUID.randomUUID().toString();

        assertThatThrownBy(() -> cercas(PAULA).criarCerca(area("Teste da operadora", TipoArea.RISCO, TRIANGULO)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
        assertThatThrownBy(() -> cercas(PAULA).removerCerca(PedidoRemocao.newBuilder().setId(qualquer).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    private static NovaCerca area(String nome, TipoArea tipo, List<Coordenada> vertices) {
        return NovaCerca.newBuilder().setNome(nome)
                .setArea(Area.newBuilder().setTipo(tipo).addAllVertices(vertices)).build();
    }

    private static NovaCerca corredor(String nome, int veiculo) {
        return NovaCerca.newBuilder().setNome(nome)
                .setCorredor(Corredor.newBuilder().setVeiculoId(veiculo)
                        .addTrajeto(coordenada(-19.93, -44.05)).addTrajeto(coordenada(-19.92, -43.94)))
                .build();
    }

    private static Coordenada coordenada(double latitude, double longitude) {
        return Coordenada.newBuilder().setLatitudeE6((int) Math.round(latitude * 1e6))
                .setLongitudeE6((int) Math.round(longitude * 1e6)).build();
    }

    private static String campo(StatusRuntimeException erro) {
        try {
            return StatusProto.fromThrowable(erro).getDetails(0).unpack(BadRequest.class).getFieldViolations(0)
                    .getField();
        } catch (com.google.protobuf.InvalidProtocolBufferException e) {
            throw new AssertionError(e);
        }
    }
}
