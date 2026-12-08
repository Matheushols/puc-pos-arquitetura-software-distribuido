package br.pucminas.volta.engajamento.consumidores;

import br.pucminas.volta.engajamento.aplicacao.ReacoesDoEngajamento;
import br.pucminas.volta.eventos.carteira.UsuarioCadastrado;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.mensageria.consumo.ReceptorDeEventos;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Engajamento listens to {@code compras} and {@code carteira} (section 7.3). */
@Component
class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    Ouvintes(ReceptorDeEventos receptor, ReacoesDoEngajamento reacoes) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("engajamento")
                .quando(UsuarioCadastrado.class, reacoes::usuarioCadastrado)
                .quando(CompraConfirmada.class, reacoes::compraConfirmada);
    }

    @KafkaListener(topics = "compras")
    void compras(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }

    @KafkaListener(topics = "carteira")
    void carteira(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
    }
}
