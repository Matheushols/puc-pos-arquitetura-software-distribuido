package br.pucminas.martelo.aplicacao;

import org.springframework.stereotype.Component;

import br.pucminas.martelo.aplicacao.portas.CanalDeEventos;
import br.pucminas.martelo.aplicacao.portas.Eventos;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.dominio.Lote;

/** The lot and its event go to the database in the same transaction, and only then to the channel. */
@Component
class RegistroDoPregao {

    private final Lotes lotes;
    private final Eventos eventos;
    private final CanalDeEventos canal;

    RegistroDoPregao(Lotes lotes, Eventos eventos, CanalDeEventos canal) {
        this.lotes = lotes;
        this.eventos = eventos;
        this.canal = canal;
    }

    EventoPublicado registrar(Lote lote, EventoLote evento) {
        lotes.atualizar(lote);
        eventos.incluir(lote.id(), evento);
        EventoPublicado publicado = new EventoPublicado(lote.leilao().codigo(), lote.cadastro().numero(), evento);
        canal.publicar(publicado);
        return publicado;
    }
}
