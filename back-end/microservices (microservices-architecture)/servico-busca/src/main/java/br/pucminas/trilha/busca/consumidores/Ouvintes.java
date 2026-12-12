package br.pucminas.trilha.busca.consumidores;

import br.pucminas.trilha.busca.eventos.CursoAtualizado;
import br.pucminas.trilha.busca.eventos.CursoDespublicado;
import br.pucminas.trilha.busca.eventos.CursoPublicado;
import br.pucminas.trilha.busca.eventos.NotaDoCursoAtualizada;
import br.pucminas.trilha.busca.indice.IndiceDeCursos;
import br.pucminas.trilha.plataforma.consumo.ReceptorDeEventos;
import br.pucminas.trilha.plataforma.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Section 9.2: the index is built only from events. */
@Component
public class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final Rotas rotas;

    public Ouvintes(ReceptorDeEventos receptor, IndiceDeCursos indice) {
        this.receptor = receptor;
        this.rotas = Rotas.doConsumidor("busca")
                .quando(CursoPublicado.class, e -> indice.publicarCurso(e.cursoId(), e.versao(), e.titulo(),
                        e.descricao(), e.categoria(), e.nivel(), e.precoAvulso(), e.duracaoTotalSegundos()))
                .quando(CursoAtualizado.class, e -> indice.publicarCurso(e.cursoId(), e.versao(), e.titulo(),
                        e.descricao(), e.categoria(), e.nivel(), e.precoAvulso(), e.duracaoTotalSegundos()))
                .quando(CursoDespublicado.class, e -> indice.despublicarCurso(e.cursoId(), e.versao()))
                .quando(NotaDoCursoAtualizada.class, e -> indice.atualizarNota(e.cursoId(), e.nota(),
                        e.totalAvaliacoes()));
    }

    @KafkaListener(topics = {"catalogo", "avaliacoes"})
    void receber(ConsumerRecord<String, String> mensagem) {
        receptor.receber(mensagem, rotas);
    }
}
