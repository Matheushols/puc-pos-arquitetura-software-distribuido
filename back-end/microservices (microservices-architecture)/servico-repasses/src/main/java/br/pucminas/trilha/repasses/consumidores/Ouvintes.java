package br.pucminas.trilha.repasses.consumidores;

import br.pucminas.trilha.plataforma.consumo.ReceptorDeEventos;
import br.pucminas.trilha.plataforma.consumo.Rotas;
import br.pucminas.trilha.repasses.aplicacao.Lancamentos;
import br.pucminas.trilha.repasses.eventos.AssinaturaCobrada;
import br.pucminas.trilha.repasses.eventos.CursoAtualizado;
import br.pucminas.trilha.repasses.eventos.CursoPublicado;
import br.pucminas.trilha.repasses.eventos.MinutosAssistidosDoDia;
import br.pucminas.trilha.repasses.eventos.Reembolsado;
import br.pucminas.trilha.repasses.eventos.VendaAvulsaConfirmada;
import br.pucminas.trilha.repasses.persistencia.Livro;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Repasses reads catalog, subscriptions and learning (section 16.2). */
@Component
public class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    public Ouvintes(ReceptorDeEventos receptor, Livro livro, Lancamentos lancamentos) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("repasses")
                .quando(CursoPublicado.class, e -> livro.registrarCurso(e.cursoId(), e.instrutorId(), e.titulo()))
                .quando(CursoAtualizado.class, e -> livro.registrarCurso(e.cursoId(), e.instrutorId(), e.titulo()))
                .quando(VendaAvulsaConfirmada.class, lancamentos::vendaConfirmada)
                .quando(AssinaturaCobrada.class, lancamentos::assinaturaCobrada)
                .quando(Reembolsado.class, lancamentos::reembolsado)
                .quando(MinutosAssistidosDoDia.class, lancamentos::minutosDoDia);
    }

    @KafkaListener(topics = {"catalogo", "assinaturas", "aprendizado"})
    void receber(ConsumerRecord<String, String> mensagem) {
        receptor.receber(mensagem, rotas);
    }
}
