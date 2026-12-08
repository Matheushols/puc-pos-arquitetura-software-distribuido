package br.pucminas.volta.notificacoes.consumidores;

import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.TipoEvento;
import br.pucminas.volta.mensageria.consumo.ReceptorDeEventos;
import br.pucminas.volta.mensageria.consumo.Rotas;
import br.pucminas.volta.notificacoes.aplicacao.ReacoesDasNotificacoes;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Notificações hears almost everything (section 7.3); {@code Redacao} decides what becomes a message. */
@Component
class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    Ouvintes(ReceptorDeEventos receptor, ReacoesDasNotificacoes reacoes) {
        this.receptor = receptor;
        Rotas rotas = Rotas.doConsumidor("notificacoes");
        for (TipoEvento tipo : TipoEvento.values()) {
            rotas = quando(rotas, tipo.classe(), reacoes);
        }
        this.rotas = rotas;
    }

    private static <T extends Evento> Rotas quando(Rotas rotas, Class<T> classe, ReacoesDasNotificacoes reacoes) {
        return rotas.quando(classe, reacoes::notificar);
    }

    @KafkaListener(id = "notificacoes", idIsGroup = false, topics = {"compras", "antifraude", "cashback", "carteira", "engajamento"})
    void receber(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }
}
