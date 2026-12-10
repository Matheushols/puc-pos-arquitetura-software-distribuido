package br.pucminas.plateia.unidade.fila;

import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.EstadoFila;
import br.pucminas.plateia.modelo.PosicaoFila;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.unidade.apoio.Cenario;
import br.pucminas.plateia.unidade.apoio.ClusterDeTeste;
import br.pucminas.plateia.unidade.apoio.Cpfs;
import br.pucminas.plateia.unidade.apoio.Shows;
import br.pucminas.plateia.unidade.apoio.Unidade;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FilaTest {

    private ClusterDeTeste cluster;

    @BeforeAll
    void iniciar() {
        cluster = ClusterDeTeste.iniciar(3);
    }

    @AfterAll
    void parar() {
        cluster.close();
    }

    private void avancar(String showId) {
        Show show = cluster.unidade(0).grade.show(showId).orElseThrow();
        cluster.unidades.stream().filter(u -> u.grade.donoDaChave(showId)).forEach(u -> u.fila.avancar(show));
    }

    @Test
    void t12_antessalaComMilPessoasRecebePosicoesSorteadasSemRepeticao() {
        String showId = "antessala-t12";
        cluster.unidade(0).shows.cadastrar(Shows.turne(showId, "AT", cluster.relogio.instant().plus(Duration.ofHours(1)), 100));
        cluster.esperarReplicacao(showId);
        List<String> porChegada = new ArrayList<>();
        for (int i = 0; i < 1_000; i++) {
            RespostaFila resposta = cluster.unidade(i % 3).fila.entrar(showId, Cpfs.numero(12_000 + i), null);
            assertThat(resposta.estado()).isEqualTo(EstadoFila.ANTESSALA);
            porChegada.add(resposta.tokenFila());
        }

        cluster.relogio.avancar(Duration.ofHours(1));
        avancar(showId);

        List<Long> posicoes = porChegada.stream()
                .map(token -> cluster.unidade(1).grade.fila().get(token))
                .map(PosicaoFila::posicao)
                .toList();
        assertThat(new HashSet<>(posicoes)).containsExactlyInAnyOrderElementsOf(
                LongStream.rangeClosed(1, 1_000).boxed().toList());
        assertThat(posicoes).isNotEqualTo(LongStream.rangeClosed(1, 1_000).boxed().toList());

        RespostaFila depois = cluster.unidade(2).fila.entrar(showId, Cpfs.numero(13_500), null);
        assertThat(depois.posicao()).isEqualTo(1_001);
    }

    @Test
    void t13_mesmoCpfEmDoisDispositivosTemUmaPosicaoSo() {
        Cenario cenario = Cenario.aberto(cluster);
        avancar(cenario.showId);

        RespostaFila celular = cluster.unidade(0).fila.entrar(cenario.showId, Cpfs.numero(13), "celular");
        RespostaFila notebook = cluster.unidade(1).fila.entrar(cenario.showId, Cpfs.numero(13), "notebook");
        RespostaFila outraPessoaNoCelular = cluster.unidade(2).fila.entrar(cenario.showId, Cpfs.numero(14), "celular");

        assertThat(notebook.tokenFila()).isEqualTo(celular.tokenFila());
        assertThat(outraPessoaNoCelular.tokenFila()).isEqualTo(celular.tokenFila());
        assertThat(cluster.unidade(0).grade.sequenciaFila(cenario.showId).get()).isEqualTo(1);
    }

    @Test
    void admiteNoRitmoDeCemPorSegundoEPerdeAVezDepoisDeCincoMinutos() {
        Cenario cenario = Cenario.aberto(cluster);
        avancar(cenario.showId);
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            tokens.add(cluster.unidade(i % 3).fila.entrar(cenario.showId, Cpfs.numero(20_000 + i), null).tokenFila());
        }

        avancar(cenario.showId);
        cluster.relogio.avancar(Duration.ofSeconds(1));
        Unidade unidade = cluster.unidade(1);
        RespostaFila primeiro = unidade.fila.consultar(tokens.getFirst());
        RespostaFila ultimo = unidade.fila.consultar(tokens.getLast());

        assertThat(primeiro.estado()).isEqualTo(EstadoFila.ADMITIDO);
        assertThat(primeiro.tokenAdmissao()).isNotBlank();
        assertThat(ultimo.estado()).isEqualTo(EstadoFila.AGUARDANDO);
        assertThat(ultimo.pessoasAFrente()).isEqualTo(49);

        cluster.relogio.avancar(Duration.ofMinutes(5));
        assertThat(unidade.fila.consultar(tokens.getFirst()).estado()).isEqualTo(EstadoFila.PERDEU_A_VEZ);
    }

    @Test
    void t15_avisaQueProvavelmenteEsgotaAntesDaVez() {
        Cenario cenario = Cenario.comPista(cluster, 10);
        avancar(cenario.showId);
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            tokens.add(cluster.unidade(i % 3).fila.entrar(cenario.showId, Cpfs.numero(30_000 + i), null).tokenFila());
        }
        cluster.relogio.avancar(Duration.ofSeconds(2));

        RespostaFila perto = cluster.unidade(0).fila.consultar(tokens.get(9));
        RespostaFila longe = cluster.unidade(0).fila.consultar(tokens.getLast());

        // 810 tickets / 2.5 per purchase = 324 purchases, fewer than the 399 people ahead.
        assertThat(perto.aviso()).isNull();
        assertThat(longe.aviso()).isEqualTo(RespostaFila.Aviso.PROVAVEL_ESGOTAR_ANTES);
        assertThat(longe.pessoasAFrente()).isEqualTo(399);
        assertThat(longe.mensagem()).startsWith("Há mais pessoas à sua frente");
    }

    @Test
    void quandoEsgotaAFilaEEncerrada() {
        Cenario cenario = Cenario.aberto(cluster);
        avancar(cenario.showId);
        String token = cluster.unidade(0).fila.entrar(cenario.showId, Cpfs.numero(40_000), null).tokenFila();
        for (String setor : List.of(cenario.pista, cenario.cadeiraInferior, cenario.cadeiraSuperior)) {
            cluster.unidade(0).grade.contadores().set(setor, new ContadorSetor(setor, 0, 0, 100));
        }
        cluster.relogio.avancar(Duration.ofSeconds(2));

        RespostaFila resposta = cluster.unidade(2).fila.consultar(token);

        assertThat(resposta.estado()).isEqualTo(EstadoFila.ENCERRADO);
        assertThat(resposta.aviso()).isEqualTo(RespostaFila.Aviso.ESGOTADO);
    }
}
