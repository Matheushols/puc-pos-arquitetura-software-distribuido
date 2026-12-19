package br.pucminas.garagem.interacoes.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.garagem.interacoes.dominio.AnuncioRef;
import br.pucminas.garagem.interacoes.dominio.AnunciosRef;

@Repository
class AnuncioRefRepository implements AnunciosRef {

    private static final String SELECT = "SELECT id, vendedor_id, preco_atual, status FROM anuncio_ref WHERE id ";

    private final JdbcClient jdbc;

    AnuncioRefRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<AnuncioRef> porId(UUID id) {
        return jdbc.sql(SELECT + "= :id").param("id", id).query(AnuncioRefRepository::ler).optional();
    }

    @Override
    public Optional<AnuncioRef> travar(UUID id) {
        return jdbc.sql(SELECT + "= :id FOR UPDATE").param("id", id).query(AnuncioRefRepository::ler).optional();
    }

    @Override
    public List<AnuncioRef> porIds(Collection<UUID> ids) {
        return jdbc.sql(SELECT + "IN (:ids)").param("ids", ids).query(AnuncioRefRepository::ler).list();
    }

    @Override
    public void guardar(AnuncioRef anuncio, Instant quando) {
        jdbc.sql("""
                INSERT INTO anuncio_ref (id, vendedor_id, preco_atual, status, encerrado_em)
                VALUES (:id, :vendedor, :preco, :status, CASE WHEN :status = 'VENDIDO' THEN :quando::timestamptz END)
                ON CONFLICT (id) DO UPDATE SET preco_atual = excluded.preco_atual, status = excluded.status,
                                               encerrado_em = excluded.encerrado_em
                """)
                .param("id", anuncio.id()).param("vendedor", anuncio.vendedorId())
                .param("preco", anuncio.precoAtual()).param("status", anuncio.status())
                .param("quando", Colunas.noBanco(quando)).update();
    }

    private static AnuncioRef ler(ResultSet linha, int numero) throws SQLException {
        return new AnuncioRef(Colunas.uuid(linha, "id"), Colunas.uuid(linha, "vendedor_id"),
                linha.getBigDecimal("preco_atual"), linha.getString("status"));
    }
}
