package br.pucminas.volta.notificacoes.consumidores;

import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.TipoEvento;
import br.pucminas.volta.mensageria.consumo.Assinante;
import br.pucminas.volta.mensageria.consumo.Rotas;
import br.pucminas.volta.notificacoes.aplicacao.ReacoesDasNotificacoes;
import org.springframework.stereotype.Component;

/** Notificações hears almost everything (section 7.3); {@code Redacao} decides what becomes a message. */
@Component
class Ouvintes implements Assinante {

    private final Rotas rotas;

    Ouvintes(ReacoesDasNotificacoes reacoes) {
        Rotas rotas = Rotas.doConsumidor("notificacoes");
        for (TipoEvento tipo : TipoEvento.values()) {
            rotas = quando(rotas, tipo.classe(), reacoes);
        }
        this.rotas = rotas;
    }

    private static <T extends Evento> Rotas quando(Rotas rotas, Class<T> classe, ReacoesDasNotificacoes reacoes) {
        return rotas.quando(classe, reacoes::notificar);
    }

    @Override
    public Rotas rotas() {
        return rotas;
    }
}
