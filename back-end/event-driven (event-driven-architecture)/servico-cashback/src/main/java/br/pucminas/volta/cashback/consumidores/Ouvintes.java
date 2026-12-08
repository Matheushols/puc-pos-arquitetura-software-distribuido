package br.pucminas.volta.cashback.consumidores;

import br.pucminas.volta.cashback.aplicacao.ReacoesDoCashback;
import br.pucminas.volta.eventos.antifraude.AnaliseConcluida;
import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
import br.pucminas.volta.mensageria.consumo.ReceptorDeEventos;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** The three topics Cashback subscribes to (section 7.3), one listener each, all as the consumer "cashback". */
@Component
class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    Ouvintes(ReceptorDeEventos receptor, ReacoesDoCashback reacoes) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("cashback")
                .quando(CompraRegistrada.class, reacoes::compraRegistrada)
                .quando(CompraConfirmada.class, reacoes::compraConfirmada)
                .quando(CompraCancelada.class, reacoes::compraCancelada)
                .quando(CompraAvaliada.class, reacoes::compraAvaliada)
                .quando(AnaliseConcluida.class, reacoes::analiseConcluida)
                .quando(NivelAlterado.class, reacoes::nivelAlterado);
    }

    @KafkaListener(topics = "compras")
    void compras(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }

    @KafkaListener(topics = "antifraude")
    void antifraude(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }

    @KafkaListener(topics = "engajamento")
    void engajamento(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }
}
