package br.pucminas.garagem.interacoes.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;

import br.pucminas.garagem.plataforma.paginacao.Cursor;
import br.pucminas.garagem.plataforma.paginacao.Pagina;

/** Small conversions shared by the repositories. */
final class Colunas {

    private Colunas() {
    }

    static UUID uuid(ResultSet linha, String coluna) throws SQLException {
        return linha.getObject(coluna, UUID.class);
    }

    static Instant instante(ResultSet linha, String coluna) throws SQLException {
        return linha.getObject(coluna, OffsetDateTime.class).toInstant();
    }

    static OffsetDateTime noBanco(Instant instante) {
        return instante.atOffset(ZoneOffset.UTC);
    }

    static StatementSpec comCursor(StatementSpec consulta, Pagina pagina) {
        Cursor cursor = pagina.depoisDe();
        return cursor == null ? consulta
                : consulta.param("instanteDoCursor", noBanco(cursor.instante())).param("idDoCursor", cursor.id());
    }

    /** @param tabela constant of the repository, never text from the client */
    static Map<UUID, Integer> totaisPorAnuncio(JdbcClient jdbc, String tabela, Collection<UUID> anuncios) {
        Map<UUID, Integer> totais = new HashMap<>();
        jdbc.sql("SELECT anuncio_id, count(*) AS total FROM " + tabela
                + " WHERE anuncio_id IN (:ids) GROUP BY anuncio_id").param("ids", anuncios)
                .query(linha -> {
                    totais.put(uuid(linha, "anuncio_id"), linha.getInt("total"));
                });
        return totais;
    }
}
