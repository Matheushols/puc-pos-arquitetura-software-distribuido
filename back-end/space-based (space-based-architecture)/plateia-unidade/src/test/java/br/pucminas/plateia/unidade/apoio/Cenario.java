package br.pucminas.plateia.unidade.apoio;

import br.pucminas.plateia.modelo.EstadoFila;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.modelo.TipoIngresso;
import br.pucminas.plateia.unidade.fila.RespostaFila;
import br.pucminas.plateia.unidade.reserva.PedidoReserva;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** One show per test, with its own ids, already open for sale. */
public final class Cenario {

    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    public final ClusterDeTeste cluster;
    public final String showId;
    public final String pista;
    public final String cadeiraInferior;
    public final String cadeiraSuperior;

    private Cenario(ClusterDeTeste cluster, int capacidadePista) {
        int n = SEQUENCIA.incrementAndGet();
        this.cluster = cluster;
        this.showId = "turne-horizonte-" + n;
        String prefixo = "T" + n;
        this.pista = prefixo + "PISTA";
        this.cadeiraInferior = prefixo + "CI";
        this.cadeiraSuperior = prefixo + "CS";
        cluster.unidade(0).shows.cadastrar(Shows.turne(showId, prefixo, cluster.relogio.instant()
                .plus(Duration.ofSeconds(1)), capacidadePista));
        cluster.esperarReplicacao(showId);
        cluster.relogio.avancar(Duration.ofSeconds(2));
    }

    public static Cenario aberto(ClusterDeTeste cluster) {
        return new Cenario(cluster, 1_000);
    }

    public static Cenario comPista(ClusterDeTeste cluster, int capacidadePista) {
        return new Cenario(cluster, capacidadePista);
    }

    public Show show() {
        return cluster.unidade(0).grade.show(showId).orElseThrow();
    }

    public String lugarCi(String fila, int numero) {
        return cadeiraInferior + "-" + fila + "-" + numero;
    }

    public static PedidoReserva.Item item(String lugarId, TipoIngresso tipo, String cpf) {
        return new PedidoReserva.Item(lugarId, tipo, cpf);
    }

    public PedidoReserva pedido(String setorId, PedidoReserva.Item... itens) {
        return new PedidoReserva(setorId, List.of(itens));
    }

    /** Enters the waiting room, runs the draw and the admission, and returns the admission token. */
    public String admitir(int unidade, String cpf, String dispositivo) {
        RespostaFila entrada = cluster.unidade(unidade).fila.entrar(showId, cpf, dispositivo);
        for (int tentativa = 0; tentativa < 50; tentativa++) {
            cluster.unidades.forEach(u -> {
                if (u.grade.donoDaChave(showId)) {
                    u.fila.avancar(show());
                }
            });
            RespostaFila resposta = cluster.unidade(unidade).fila.consultar(entrada.tokenFila());
            if (resposta.estado() == EstadoFila.ADMITIDO) {
                return resposta.tokenAdmissao();
            }
            cluster.relogio.avancar(Duration.ofMillis(600));
        }
        throw new AssertionError("Não foi admitido: " + cpf);
    }
}
