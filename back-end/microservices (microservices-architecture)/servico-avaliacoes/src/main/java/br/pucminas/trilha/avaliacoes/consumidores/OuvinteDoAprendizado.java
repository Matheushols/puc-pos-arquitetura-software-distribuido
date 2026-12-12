package br.pucminas.trilha.avaliacoes.consumidores;

import br.pucminas.trilha.avaliacoes.eventos.AcessoRevogado;
import br.pucminas.trilha.avaliacoes.eventos.ProgressoMarcado;
import br.pucminas.trilha.avaliacoes.persistencia.RepositorioDeAvaliacoes;
import br.pucminas.trilha.plataforma.consumo.ReceptorDeEventos;
import br.pucminas.trilha.plataforma.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** RN13 without asking Aprendizado: who passed 30% arrives by event. A refund takes the right back. */
@Component
public class OuvinteDoAprendizado {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    public OuvinteDoAprendizado(ReceptorDeEventos receptor, RepositorioDeAvaliacoes avaliacoes) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("avaliacoes")
                .quando(ProgressoMarcado.class, e -> avaliacoes.tornarElegivel(e.alunoId(), e.cursoId(), e.percentual()))
                .quando(AcessoRevogado.class, e -> avaliacoes.retirarElegibilidade(e.alunoId(), e.cursoId()));
    }

    @KafkaListener(topics = "aprendizado")
    void receber(ConsumerRecord<String, String> mensagem) {
        receptor.receber(mensagem, rotas);
    }
}
