package br.pucminas.trilha.catalogo.persistencia;

import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.dominio.StatusCurso;
import br.pucminas.trilha.plataforma.eventos.Envelope;
import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.plataforma.eventos.JsonEventos;
import br.pucminas.trilha.plataforma.rastreamento.Correlacao;
import br.pucminas.trilha.plataforma.rastreamento.Rastreamento;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import static org.springframework.data.mongodb.core.query.Criteria.where;

@Repository
public class RepositorioDeCursos {

    private static final String COLECAO = "cursos";

    private final MongoTemplate mongo;
    private final Clock relogio;

    public RepositorioDeCursos(MongoTemplate mongo, Clock relogio) {
        this.mongo = mongo;
        this.relogio = relogio;
    }

    public Optional<Curso> buscar(String id) {
        return Optional.ofNullable(mongo.findById(id, CursoDocumento.class)).map(CursoDocumento::paraDominio);
    }

    public boolean existe(String id) {
        return mongo.exists(Query.query(where("_id").is(id)), CursoDocumento.class);
    }

    /**
     * Writes the course and appends its events to the outbox in one update of one document. The update never rewrites
     * the outbox, so it cannot bring back events the relay already removed.
     */
    public void salvar(Curso curso, Evento... eventos) {
        Document campos = new Document();
        mongo.getConverter().write(CursoDocumento.de(curso), campos);
        Update atualizacao = new Update();
        campos.forEach((campo, valor) -> {
            if (!"_id".equals(campo) && !CursoDocumento.OUTBOX.equals(campo) && !"_class".equals(campo)) {
                atualizacao.set(campo, valor);
            }
        });
        if (eventos.length > 0) {
            atualizacao.push(CursoDocumento.OUTBOX).each(paraOutbox(eventos));
        }
        mongo.upsert(Query.query(where("_id").is(curso.id())), atualizacao, CursoDocumento.class);
    }

    public List<Curso> publicadosMaisRecentes(int limite) {
        Query consulta = Query.query(where("status").is(StatusCurso.PUBLICADO))
                .with(Sort.by(Sort.Direction.DESC, "publicadoEm"))
                .limit(limite);
        return mongo.find(consulta, CursoDocumento.class).stream().map(CursoDocumento::paraDominio).toList();
    }

    public List<Curso> publicados() {
        return mongo.find(Query.query(where("status").is(StatusCurso.PUBLICADO)), CursoDocumento.class).stream()
                .map(CursoDocumento::paraDominio).toList();
    }

    /** Documents with events waiting, for the relay. Only the id and the outbox are read. */
    List<OutboxDoCurso> comEventosPendentes(int limite) {
        Query consulta = Query.query(new Criteria(CursoDocumento.OUTBOX + ".0").exists(true)).limit(limite);
        consulta.fields().include("_id", CursoDocumento.OUTBOX);
        return mongo.find(consulta, OutboxDoCurso.class, COLECAO);
    }

    void removerDaOutbox(String cursoId, List<String> eventoIds) {
        Update retirada = new Update().pull(CursoDocumento.OUTBOX,
                new Document("eventoId", new Document("$in", eventoIds)));
        mongo.updateFirst(Query.query(where("_id").is(cursoId)), retirada, CursoDocumento.class);
    }

    private Object[] paraOutbox(Evento[] eventos) {
        Object[] documentos = new Object[eventos.length];
        for (int i = 0; i < eventos.length; i++) {
            Envelope envelope = Envelope.de(eventos[i], Correlacao.atual(), Rastreamento.traceparentAtual(),
                    relogio.instant());
            EventoNaOutbox naOutbox = new EventoNaOutbox(envelope.eventoId().toString(), eventos[i].topico(),
                    eventos[i].chave(), JsonEventos.escrever(envelope), envelope.traceparent());
            Document documento = new Document();
            mongo.getConverter().write(naOutbox, documento);
            documento.remove("_class");
            documentos[i] = documento;
        }
        return documentos;
    }
}
