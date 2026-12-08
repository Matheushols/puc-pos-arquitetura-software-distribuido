package br.pucminas.volta.carteira.consumidores;

import br.pucminas.volta.carteira.aplicacao.ReacoesDaCarteira;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.mensageria.consumo.ReceptorDeEventos;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Carteira listens to {@code cashback} and {@code engajamento} (section 7.3). */
@Component
class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    Ouvintes(ReceptorDeEventos receptor, ReacoesDaCarteira reacoes) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("carteira")
                .quando(CashbackPendenteCriado.class, reacoes::cashbackPendente)
                .quando(CashbackLiberado.class, reacoes::cashbackLiberado)
                .quando(CashbackEstornado.class, reacoes::cashbackEstornado)
                .quando(BonusIndicacaoConcedido.class, reacoes::bonusIndicacao);
    }

    @KafkaListener(topics = "cashback")
    void cashback(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }

    @KafkaListener(topics = "engajamento")
    void engajamento(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }
}
