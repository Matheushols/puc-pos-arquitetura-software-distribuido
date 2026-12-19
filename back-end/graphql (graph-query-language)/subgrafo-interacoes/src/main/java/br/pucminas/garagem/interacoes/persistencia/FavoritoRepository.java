package br.pucminas.garagem.interacoes.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.garagem.interacoes.dominio.Favorito;
import br.pucminas.garagem.interacoes.dominio.Favoritos;
import br.pucminas.garagem.plataforma.paginacao.Pagina;

@Repository
class FavoritoRepository implements Favoritos {

    private final JdbcClient jdbc;

    FavoritoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void incluir(Favorito favorito) {
        jdbc.sql("""
                INSERT INTO favorito (comprador_id, anuncio_id, preco_quando_favoritou, criado_em)
                VALUES (:comprador, :anuncio, :preco, :criado) ON CONFLICT DO NOTHING
                """)
                .param("comprador", favorito.compradorId()).param("anuncio", favorito.anuncioId())
                .param("preco", favorito.precoQuandoFavoritou())
                .param("criado", Colunas.noBanco(favorito.criadoEm())).update();
    }

    @Override
    public void remover(UUID compradorId, UUID anuncioId) {
        jdbc.sql("DELETE FROM favorito WHERE comprador_id = :comprador AND anuncio_id = :anuncio")
                .param("comprador", compradorId).param("anuncio", anuncioId).update();
    }

    @Override
    public List<Favorito> doComprador(UUID compradorId, Pagina pagina) {
        String depois = pagina.depoisDe() == null ? ""
                : "AND (criado_em, anuncio_id) < (:instanteDoCursor, :idDoCursor) ";
        return Colunas.comCursor(jdbc.sql("""
                SELECT comprador_id, anuncio_id, preco_quando_favoritou, criado_em FROM favorito
                WHERE comprador_id = :comprador %s ORDER BY criado_em DESC, anuncio_id DESC LIMIT :limite
                """.formatted(depois)).param("comprador", compradorId).param("limite", pagina.limite()), pagina)
                .query((linha, numero) -> new Favorito(Colunas.uuid(linha, "comprador_id"),
                        Colunas.uuid(linha, "anuncio_id"), linha.getBigDecimal("preco_quando_favoritou"),
                        Colunas.instante(linha, "criado_em")))
                .list();
    }

    @Override
    public int contarDoComprador(UUID compradorId) {
        return jdbc.sql("SELECT count(*) FROM favorito WHERE comprador_id = :comprador")
                .param("comprador", compradorId).query(Integer.class).single();
    }

    @Override
    public Map<UUID, Integer> totais(Collection<UUID> anuncios) {
        return Colunas.totaisPorAnuncio(jdbc, "favorito", anuncios);
    }

    @Override
    public Set<UUID> favoritados(UUID compradorId, Collection<UUID> anuncios) {
        return jdbc.sql("SELECT anuncio_id FROM favorito WHERE comprador_id = :comprador AND anuncio_id IN (:ids)")
                .param("comprador", compradorId).param("ids", anuncios).query(UUID.class).set();
    }
}
