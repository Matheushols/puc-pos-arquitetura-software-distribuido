package br.pucminas.martelo.aplicacao;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Eventos;
import br.pucminas.martelo.aplicacao.portas.Leiloes;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.dominio.Leilao;
import br.pucminas.martelo.dominio.Lote;
import br.pucminas.martelo.dominio.StatusLote;

/** RF05 and RF08: what a connection needs when it enters, or comes back to, an auction (section 10.3). */
@Service
public class RecuperarEventos {

    /**
     * For all the lots of one entry together, so the answer fits in the send queue. A lot that does not fit gets
     * only its current state, and the app reads the history by REST.
     */
    static final int MAXIMO = 500;

    private final Leiloes leiloes;
    private final Lotes lotes;
    private final Eventos eventos;

    RecuperarEventos(Leiloes leiloes, Lotes lotes, Eventos eventos) {
        this.leiloes = leiloes;
        this.lotes = lotes;
        this.eventos = eventos;
    }

    /** The lot and what was missed of it. {@code eventos} is empty when nothing was missed, or too much. */
    public record Recuperacao(Lote lote, List<EventoLote> eventos) {
    }

    /**
     * The lot on the floor and the ones the client says it was following. A single snapshot of the database: the
     * state sent last is exactly the one left by the last recovered event.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Recuperacao> executar(String codigo, Map<Integer, Long> ultimaSequencia) {
        Leilao leilao = leiloes.porCodigo(codigo)
                .orElseThrow(() -> new ErroDePregao(CodigoErro.LEILAO_NAO_ENCONTRADO));
        List<Recuperacao> recuperacoes = new ArrayList<>();
        int restante = MAXIMO;
        for (Lote lote : emPregaoPrimeiro(lotes.doLeilao(leilao.id()))) {
            Long ultima = ultimaSequencia.get(lote.cadastro().numero());
            if (ultima != null || emPregao(lote)) {
                List<EventoLote> perdidos = perdidos(lote, ultima, restante);
                restante -= perdidos.size();
                recuperacoes.add(new Recuperacao(lote, perdidos));
            }
        }
        return recuperacoes;
    }

    private static List<Lote> emPregaoPrimeiro(List<Lote> lotes) {
        return lotes.stream().sorted(Comparator.comparing(lote -> !emPregao(lote))).toList();
    }

    private List<EventoLote> perdidos(Lote lote, Long ultima, int maximo) {
        long atual = lote.estado().sequencia();
        if (ultima == null || ultima < 0 || ultima >= atual || atual - ultima > maximo) {
            return List.of();
        }
        return eventos.depoisDe(lote.id(), ultima, maximo);
    }

    private static boolean emPregao(Lote lote) {
        return lote.estado().status() == StatusLote.ABERTO || lote.estado().status() == StatusLote.PAUSADO;
    }
}
