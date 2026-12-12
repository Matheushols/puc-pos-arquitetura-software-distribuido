package br.pucminas.trilha.assinaturas.consumidores;

import br.pucminas.trilha.assinaturas.eventos.CursoAtualizado;
import br.pucminas.trilha.assinaturas.eventos.CursoDespublicado;
import br.pucminas.trilha.assinaturas.eventos.CursoPublicado;
import br.pucminas.trilha.assinaturas.persistencia.CursosAVenda;
import br.pucminas.trilha.plataforma.consumo.ReceptorDeEventos;
import br.pucminas.trilha.plataforma.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Keeps the price of each course on sale (section 10.3): a purchase never calls the Catalogo. */
@Component
public class OuvinteDoCatalogo {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    public OuvinteDoCatalogo(ReceptorDeEventos receptor, CursosAVenda cursos) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("assinaturas")
                .quando(CursoPublicado.class, e -> cursos.publicar(e.cursoId(), e.versao(), e.titulo(), e.precoAvulso()))
                .quando(CursoAtualizado.class, e -> cursos.publicar(e.cursoId(), e.versao(), e.titulo(), e.precoAvulso()))
                .quando(CursoDespublicado.class, e -> cursos.retirar(e.cursoId()));
    }

    @KafkaListener(topics = "catalogo")
    void receber(ConsumerRecord<String, String> mensagem) {
        receptor.receber(mensagem, rotas);
    }
}
