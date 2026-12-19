package br.pucminas.garagem.anuncios.persistencia;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.garagem.anuncios.dominio.Foto;
import br.pucminas.garagem.anuncios.dominio.Fotos;

@Repository
class FotoRepository implements Fotos {

    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate emLote;

    FotoRepository(JdbcClient jdbc, NamedParameterJdbcTemplate emLote) {
        this.jdbc = jdbc;
        this.emLote = emLote;
    }

    @Override
    public Map<UUID, Foto> capas(Collection<UUID> anuncios) {
        return consultar("AND ordem = 1", anuncios).stream()
                .collect(Collectors.toMap(Foto::anuncioId, Function.identity()));
    }

    @Override
    public Map<UUID, List<Foto>> dosAnuncios(Collection<UUID> anuncios) {
        return consultar("ORDER BY ordem", anuncios).stream().collect(Collectors.groupingBy(Foto::anuncioId));
    }

    @Override
    public int contar(UUID anuncioId) {
        return jdbc.sql("SELECT count(*) FROM foto WHERE anuncio_id = :id")
                .param("id", anuncioId).query(Integer.class).single();
    }

    @Override
    public void acrescentar(UUID anuncioId, int aPartirDe, List<String> urls) {
        if (urls.isEmpty()) {
            return;
        }
        SqlParameterSource[] linhas = IntStream.range(0, urls.size())
                .mapToObj(indice -> new MapSqlParameterSource("id", UUID.randomUUID())
                        .addValue("anuncio", anuncioId)
                        .addValue("ordem", aPartirDe + indice)
                        .addValue("url", urls.get(indice)))
                .toArray(SqlParameterSource[]::new);
        emLote.batchUpdate("INSERT INTO foto (id, anuncio_id, ordem, url) VALUES (:id, :anuncio, :ordem, :url)",
                linhas);
    }

    private List<Foto> consultar(String complemento, Collection<UUID> anuncios) {
        return jdbc.sql("SELECT anuncio_id, ordem, url FROM foto WHERE anuncio_id IN (:ids) " + complemento)
                .param("ids", anuncios)
                .query((linha, numero) -> new Foto(linha.getObject("anuncio_id", UUID.class),
                        linha.getInt("ordem"), linha.getString("url")))
                .list();
    }
}
