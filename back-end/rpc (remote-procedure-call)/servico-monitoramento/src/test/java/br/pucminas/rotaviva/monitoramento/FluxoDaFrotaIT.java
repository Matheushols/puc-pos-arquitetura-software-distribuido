package br.pucminas.rotaviva.monitoramento;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import br.pucminas.rotaviva.monitoramento.grpc.CadastroDeVeiculos;
import br.pucminas.rotaviva.monitoramento.grpc.ClienteFrota;
import br.pucminas.rotaviva.monitoramento.persistencia.AvaliacaoRepository;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.plataforma.grpc.FabricaDeCanais;
import br.pucminas.rotaviva.telemetria.v1.Posicao;

/**
 * Section 8.2 and the availability scenario of 12.1: the fleet stream drops, Monitoramento reopens it from
 * the persisted cursor, and positions that come twice are evaluated once (T17, subscriber side).
 */
class FluxoDaFrotaIT extends TesteDoMonitoramento {

    private static final Instant DEZ_HORAS = Instant.parse("2027-03-15T10:05:00-03:00");

    @Autowired
    FabricaDeCanais canais;
    @Autowired
    PropriedadesMonitoramento propriedades;
    @Autowired
    CadastroDeVeiculos cadastro;
    @Autowired
    AvaliacaoRepository avaliacoes;

    private ClienteFrota cliente;

    @AfterEach
    void pararCliente() throws InterruptedException {
        if (cliente != null) {
            var metodo = org.springframework.util.ReflectionUtils.findMethod(ClienteFrota.class, "encerrar");
            org.springframework.util.ReflectionUtils.makeAccessible(metodo);
            org.springframework.util.ReflectionUtils.invokeMethod(metodo, cliente);
        }
    }

    @Test
    void quedaDoFluxoNaoPerdeNemRepeteAvaliacao() {
        RELOGIO.definir(DEZ_HORAS.plusSeconds(60));
        cliente = new ClienteFrota(canais, comFrotaAssinada(), processador, cadastro, avaliacoes);
        cliente.iniciar();
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(INGESTAO::frotaAberta);
        assertThat(INGESTAO.pedidosDaFrota).containsExactly(0L);

        INGESTAO.empurrar(recebida(posicaoFora(0, 1_240), 1_000));
        INGESTAO.empurrar(recebida(posicaoFora(10, 1_810), 2_000));
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(() -> avaliacoes.cursor() == recebidaMs(2_000));

        INGESTAO.derrubarFrota();
        Awaitility.await().atMost(10, TimeUnit.SECONDS).until(INGESTAO::frotaAberta);
        assertThat(INGESTAO.pedidosDaFrota).containsExactly(0L, recebidaMs(2_000));

        // Ingestao resends from desde_ms: the second position again, then the third one.
        INGESTAO.empurrar(recebida(posicaoFora(10, 1_810), 2_000));
        INGESTAO.empurrar(recebida(posicaoFora(20, 2_390), 3_000));

        Awaitility.await().atMost(5, TimeUnit.SECONDS)
                .until(() -> statusDosAlertas(TipoAlerta.DESVIO_DE_ROTA).size() == 1);
        assertThat(statusDosAlertas(TipoAlerta.DESVIO_DE_ROTA)).containsExactly(StatusAlerta.ABERTO);
        assertThat(jdbc.sql("SELECT fora_seguidas FROM avaliacao_veiculo WHERE veiculo_id = 1042")
                .query(Integer.class).single()).isEqualTo(3);
    }

    private PropriedadesMonitoramento comFrotaAssinada() {
        return new PropriedadesMonitoramento(propriedades.ingestaoAlvo(), true, propriedades.metadeLarguraPadraoM(),
                propriedades.confirmacoesDesvio(), propriedades.atrasoMaximoAlertas(), propriedades.limiteAssinante(),
                propriedades.jornada());
    }

    private Posicao posicaoFora(int segundos, double metros) {
        return posicao(CAMINHAO, DEZ_HORAS.plusSeconds(segundos), aoNorteDaRota(metros), 60);
    }

    private static Posicao recebida(Posicao posicao, long milissegundos) {
        return posicao.toBuilder().setRecebidaMs(recebidaMs(milissegundos)).build();
    }

    private static long recebidaMs(long milissegundos) {
        return DEZ_HORAS.toEpochMilli() + milissegundos;
    }
}
