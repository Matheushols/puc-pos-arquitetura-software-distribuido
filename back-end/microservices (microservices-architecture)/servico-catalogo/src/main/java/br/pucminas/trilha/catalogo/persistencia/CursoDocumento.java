package br.pucminas.trilha.catalogo.persistencia;

import br.pucminas.trilha.catalogo.dominio.Conteudo;
import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.dominio.Modulo;
import br.pucminas.trilha.catalogo.dominio.Nivel;
import br.pucminas.trilha.catalogo.dominio.StatusCurso;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * The {@code cursos} collection (section 8.4): the course with modules and lessons inside, and its own outbox.
 * One document is written atomically by MongoDB, so the course and its events are saved together with no transaction.
 */
@Document("cursos")
@CompoundIndex(name = "ix_status_publicacao", def = "{'status': 1, 'publicadoEm': -1}")
public record CursoDocumento(
        @Id String id,
        @Indexed String instrutorId,
        String instrutorNome,
        String titulo,
        String descricao,
        String categoria,
        Nivel nivel,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal precoAvulso,
        int versao,
        StatusCurso status,
        List<Modulo> modulos,
        Instant criadoEm,
        Instant publicadoEm,
        List<EventoNaOutbox> outbox) {

    static final String OUTBOX = "outbox";

    static CursoDocumento de(Curso curso) {
        Conteudo conteudo = curso.conteudo();
        return new CursoDocumento(curso.id(), curso.instrutorId(), curso.instrutorNome(), conteudo.titulo(),
                conteudo.descricao(), conteudo.categoria(), conteudo.nivel(), conteudo.precoAvulso(), curso.versao(),
                curso.status(), conteudo.modulos(), curso.criadoEm(), curso.publicadoEm(), null);
    }

    Curso paraDominio() {
        return new Curso(id, instrutorId, instrutorNome,
                new Conteudo(titulo, descricao, categoria, nivel, precoAvulso, modulos), versao, status, criadoEm,
                publicadoEm);
    }
}
