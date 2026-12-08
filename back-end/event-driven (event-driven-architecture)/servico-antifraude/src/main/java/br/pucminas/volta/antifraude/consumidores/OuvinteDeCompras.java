package br.pucminas.volta.antifraude.consumidores;

import br.pucminas.volta.antifraude.aplicacao.AvaliacaoDeCompras;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.mensageria.consumo.ReceptorDeEventos;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Antifraude listens to {@code compras} and only cares about new purchases. */
@Component
class OuvinteDeCompras {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    OuvinteDeCompras(ReceptorDeEventos receptor, AvaliacaoDeCompras avaliacao) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("antifraude").quando(CompraRegistrada.class, avaliacao::avaliar);
    }

    @KafkaListener(topics = "compras")
    void receber(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }
}
