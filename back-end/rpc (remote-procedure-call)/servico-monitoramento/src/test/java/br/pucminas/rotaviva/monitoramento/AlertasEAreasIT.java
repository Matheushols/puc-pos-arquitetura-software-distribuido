package br.pucminas.rotaviva.monitoramento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.FiltroAlertas;
import br.pucminas.rotaviva.monitoramento.v1.NovoAlerta;
import br.pucminas.rotaviva.monitoramento.v1.Severidade;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/** RN07 (areas) and the Alertas contract: live stream, open alerts first, internal-only registration. */
class AlertasEAreasIT extends TesteDoMonitoramento {

    private static final Instant MEIO_DIA = Instant.parse("2027-03-15T12:00:00-03:00");
    private static final Ponto NA_AREA_DE_RISCO = new Ponto(-19_850_000, -43_570_000);
    private static final Ponto ANTES_DA_AREA = new Ponto(-19_870_000, -43_700_000);
    private static final Ponto NO_CENTRO_DE_DISTRIBUICAO = new Ponto(-19_932_100, -44_053_900);

    @Test
    void entrarNaAreaDeRiscoAlertaESairResolve() {
        RELOGIO.definir(MEIO_DIA);
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(20), ANTES_DA_AREA, 80));
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(10), NA_AREA_DE_RISCO, 80));

        assertThat(statusDosAlertas(TipoAlerta.ENTRADA_AREA_RISCO)).containsExactly(StatusAlerta.ABERTO);
        assertThat(descricoes(TipoAlerta.ENTRADA_AREA_RISCO).getFirst()).contains("BR-381");

        avaliar(posicao(1001, MEIO_DIA, ANTES_DA_AREA, 80));
        assertThat(statusDosAlertas(TipoAlerta.ENTRADA_AREA_RISCO)).containsExactly(StatusAlerta.RESOLVIDO);
    }

    @Test
    void baseRegistraChegadaESaida() {
        RELOGIO.definir(MEIO_DIA);
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(20), ANTES_DA_AREA, 80));
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(10), NO_CENTRO_DE_DISTRIBUICAO, 0));
        avaliar(posicao(1001, MEIO_DIA, ANTES_DA_AREA, 80));

        List<String> passagens = jdbc.sql("SELECT sentido FROM passagem_base ORDER BY instante")
                .query(String.class).list();
        assertThat(passagens).containsExactly("CHEGADA", "SAIDA");
        assertThat(statusDosAlertas(TipoAlerta.ENTRADA_AREA_RISCO)).isEmpty();
    }

    @Test
    void painelRecebeOsAbertosPrimeiroEDepoisOsNovos() {
        RELOGIO.definir(MEIO_DIA);
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(20), ANTES_DA_AREA, 80));
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(10), NA_AREA_DE_RISCO, 80));
        ColetorDeFluxo<Alerta> painel = new ColetorDeFluxo<>();
        Context.CancellableContext chamada = Context.current().withCancellation();
        chamada.run(() -> alertasAssincrono(PAULA).acompanharAlertas(
                FiltroAlertas.newBuilder().setIncluirAbertos(true).build(), painel));
        painel.esperar(1);

        alertas(Cabecalhos.nenhum()).registrarAlerta(NovoAlerta.newBuilder().setVeiculoId(CAMINHAO)
                .setTipo(TipoAlerta.ORDEM_SEM_CONFIRMACAO).setDescricao("Ordem ord-1 sem confirmacao").build());

        assertThat(painel.esperar(2)).extracting(Alerta::getTipo)
                .containsExactly(TipoAlerta.ENTRADA_AREA_RISCO, TipoAlerta.ORDEM_SEM_CONFIRMACAO);
        assertThat(painel.recebidas.get(1).getSeveridade()).isEqualTo(Severidade.ATENCAO);
        chamada.cancel(null);
    }

    @Test
    void filtroPorVeiculo() {
        RELOGIO.definir(MEIO_DIA);
        ColetorDeFluxo<Alerta> doCaminhao = new ColetorDeFluxo<>();
        Context.CancellableContext chamada = Context.current().withCancellation();
        chamada.run(() -> alertasAssincrono(PAULA).acompanharAlertas(
                FiltroAlertas.newBuilder().setVeiculoId(CAMINHAO).build(), doCaminhao));

        registrarInterno(1001);
        registrarInterno(CAMINHAO);

        assertThat(doCaminhao.esperar(1)).extracting(Alerta::getVeiculoId).containsExactly(CAMINHAO);
        chamada.cancel(null);
    }

    @Test
    void registrarAlertaEInterno() {
        assertThatThrownBy(() -> alertas(PAULA).registrarAlerta(NovoAlerta.newBuilder().setVeiculoId(CAMINHAO)
                .setTipo(TipoAlerta.ORDEM_SEM_CONFIRMACAO).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    @Test
    void motoristaNaoAcompanhaAlertasDaFrota() {
        ColetorDeFluxo<Alerta> app = new ColetorDeFluxo<>();

        alertasAssincrono(Cabecalhos.daBorda("app").token("token-sergio"))
                .acompanharAlertas(FiltroAlertas.getDefaultInstance(), app);

        assertThat(app.erro()).isInstanceOfSatisfying(StatusRuntimeException.class,
                erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    @Test
    void alertaResolvidoNaoEReconhecido() {
        RELOGIO.definir(MEIO_DIA);
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(20), ANTES_DA_AREA, 80));
        avaliar(posicao(1001, MEIO_DIA.minusSeconds(10), NA_AREA_DE_RISCO, 80));
        avaliar(posicao(1001, MEIO_DIA, ANTES_DA_AREA, 80));
        String id = jdbc.sql("SELECT id::text FROM alerta").query(String.class).single();

        assertThatThrownBy(() -> alertas(PAULA).reconhecerAlerta(
                br.pucminas.rotaviva.monitoramento.v1.Reconhecimento.newBuilder().setAlertaId(id).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION));
    }

    private void registrarInterno(int veiculo) {
        alertas(Cabecalhos.nenhum()).registrarAlerta(NovoAlerta.newBuilder().setVeiculoId(veiculo)
                .setTipo(TipoAlerta.ORDEM_SEM_CONFIRMACAO).build());
    }
}
