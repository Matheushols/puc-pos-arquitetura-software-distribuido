package br.pucminas.trilha.aprendizado.consumidores;

import br.pucminas.trilha.aprendizado.aplicacao.MudancasDeAcesso;
import br.pucminas.trilha.aprendizado.dominio.EstruturaDoCurso;
import br.pucminas.trilha.aprendizado.eventos.AcessoConcedido;
import br.pucminas.trilha.aprendizado.eventos.AssinaturaSuspensa;
import br.pucminas.trilha.aprendizado.eventos.AulaDoCurso;
import br.pucminas.trilha.aprendizado.eventos.CursoAtualizado;
import br.pucminas.trilha.aprendizado.eventos.CursoDespublicado;
import br.pucminas.trilha.aprendizado.eventos.CursoPublicado;
import br.pucminas.trilha.aprendizado.eventos.Reembolsado;
import br.pucminas.trilha.aprendizado.persistencia.Cursos;
import br.pucminas.trilha.plataforma.consumo.ReceptorDeEventos;
import br.pucminas.trilha.plataforma.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** The topics Aprendizado reads (section 16). */
@Component
public class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final Rotas catalogo;
    private final Rotas assinaturas;

    public Ouvintes(ReceptorDeEventos receptor, Cursos cursos, MudancasDeAcesso acessos) {
        this.receptor = receptor;
        this.catalogo = Rotas.doConsumidor("aprendizado")
                .quando(CursoPublicado.class, e -> cursos.publicar(estrutura(e.cursoId(), e.versao(), e.titulo(),
                        e.instrutorNome(), e.aulas())))
                .quando(CursoAtualizado.class, e -> cursos.publicar(estrutura(e.cursoId(), e.versao(), e.titulo(),
                        e.instrutorNome(), e.aulas())))
                .quando(CursoDespublicado.class, e -> cursos.despublicar(e.cursoId()));
        this.assinaturas = Rotas.doConsumidor("aprendizado")
                .quando(AcessoConcedido.class, acessos::concedido)
                .quando(AssinaturaSuspensa.class, acessos::suspensa)
                .quando(Reembolsado.class, acessos::reembolsado);
    }

    @KafkaListener(topics = "catalogo")
    void doCatalogo(ConsumerRecord<String, String> mensagem) {
        receptor.receber(mensagem, catalogo);
    }

    @KafkaListener(topics = "assinaturas")
    void dasAssinaturas(ConsumerRecord<String, String> mensagem) {
        receptor.receber(mensagem, assinaturas);
    }

    /** The lessons in the order of the course: module first, then the order inside it. */
    static EstruturaDoCurso estrutura(String cursoId, int versao, String titulo, String instrutorNome,
                                      List<AulaDoCurso> aulas) {
        List<AulaDoCurso> ordenadas = aulas.stream()
                .sorted(Comparator.comparingInt(AulaDoCurso::modulo).thenComparingInt(AulaDoCurso::ordem))
                .toList();
        return new EstruturaDoCurso(cursoId, versao, titulo, instrutorNome, true, IntStream.range(0, ordenadas.size())
                .mapToObj(i -> new EstruturaDoCurso.Aula(ordenadas.get(i).aulaId(), i + 1,
                        ordenadas.get(i).duracaoSegundos()))
                .toList());
    }
}
