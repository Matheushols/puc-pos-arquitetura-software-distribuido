package br.pucminas.martelo.aplicacao;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Arremates;
import br.pucminas.martelo.aplicacao.portas.Eventos;
import br.pucminas.martelo.aplicacao.portas.Lances;
import br.pucminas.martelo.aplicacao.portas.Leiloes;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.Arremate;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.dominio.Leilao;
import br.pucminas.martelo.dominio.Lote;

/** RF12 and the history that does not fit in the recovery. */
@Service
@Transactional(readOnly = true)
public class ConsultaDoPregao {

    private static final int EVENTOS_POR_PAGINA = 500;

    private final Leiloes leiloes;
    private final Lotes lotes;
    private final Eventos eventos;
    private final Lances lances;
    private final Arremates arremates;

    ConsultaDoPregao(Leiloes leiloes, Lotes lotes, Eventos eventos, Lances lances, Arremates arremates) {
        this.leiloes = leiloes;
        this.lotes = lotes;
        this.eventos = eventos;
        this.lances = lances;
        this.arremates = arremates;
    }

    /** {@code arremate} is null while the lot has not been sold. */
    public record LoteComResultado(Lote lote, Arremate arremate) {
    }

    public List<Leilao> leiloes() {
        return leiloes.todos();
    }

    public Leilao leilao(String codigo) {
        return leiloes.porCodigo(codigo).orElseThrow(() -> new ErroDePregao(CodigoErro.LEILAO_NAO_ENCONTRADO));
    }

    public List<LoteComResultado> lotes(String codigo) {
        UUID leilaoId = leilao(codigo).id();
        Map<UUID, Arremate> vendidos = arremates.doLeilao(leilaoId);
        return lotes.doLeilao(leilaoId).stream()
                .map(lote -> new LoteComResultado(lote, vendidos.get(lote.id()))).toList();
    }

    public List<EventoLote> eventos(String codigo, int numero, long depoisDe) {
        return eventos.depoisDe(lote(codigo, numero).id(), depoisDe, EVENTOS_POR_PAGINA);
    }

    public List<LanceRegistrado> lances(String codigo, int numero) {
        return lances.doLote(lote(codigo, numero).id());
    }

    private Lote lote(String codigo, int numero) {
        return lotes.doLeilao(leilao(codigo).id()).stream().filter(lote -> lote.cadastro().numero() == numero)
                .findFirst().orElseThrow(() -> new ErroDePregao(CodigoErro.LOTE_NAO_ENCONTRADO));
    }
}
