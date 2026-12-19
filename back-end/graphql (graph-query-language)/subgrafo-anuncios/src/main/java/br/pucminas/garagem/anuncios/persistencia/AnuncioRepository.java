package br.pucminas.garagem.anuncios.persistencia;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

import br.pucminas.garagem.anuncios.dominio.AlteracaoDePreco;
import br.pucminas.garagem.anuncios.dominio.Anuncio;
import br.pucminas.garagem.anuncios.dominio.Anuncios;
import br.pucminas.garagem.anuncios.dominio.Cambio;
import br.pucminas.garagem.anuncios.dominio.FiltroAnuncios;
import br.pucminas.garagem.anuncios.dominio.StatusAnuncio;
import br.pucminas.garagem.plataforma.cifra.Cifrador;
import br.pucminas.garagem.plataforma.paginacao.Cursor;
import br.pucminas.garagem.plataforma.paginacao.Pagina;

@Repository
class AnuncioRepository implements Anuncios {

    private static final String COLUNAS = """
            id, vendedor_id, codigo_fipe, titulo, marca, modelo, preco, ano, quilometragem, cambio, cidade,
            opcionais, final_placa, status, visualizacoes, publicado_em""";

    private final JdbcClient jdbc;
    private final Cifrador cifrador;

    AnuncioRepository(JdbcClient jdbc, Cifrador cifrador) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
    }

    @Override
    public List<Anuncio> buscar(FiltroAnuncios filtro, Pagina pagina) {
        CriteriosDeBusca criterios = CriteriosDeBusca.de(filtro);
        return paginar("WHERE " + criterios.sql(), criterios.parametros(), pagina);
    }

    @Override
    public int contar(FiltroAnuncios filtro) {
        CriteriosDeBusca criterios = CriteriosDeBusca.de(filtro);
        return jdbc.sql("SELECT count(*) FROM anuncio WHERE " + criterios.sql())
                .params(criterios.parametros()).query(Integer.class).single();
    }

    @Override
    public Optional<Anuncio> porId(UUID id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM anuncio WHERE id = :id")
                .param("id", id).query(AnuncioRepository::ler).optional();
    }

    @Override
    public List<Anuncio> porIds(Collection<UUID> ids) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM anuncio WHERE id IN (:ids)")
                .param("ids", ids).query(AnuncioRepository::ler).list();
    }

    @Override
    public List<Anuncio> doVendedor(UUID vendedorId, Pagina pagina) {
        return paginar("WHERE vendedor_id = :vendedor", Map.of("vendedor", vendedorId), pagina);
    }

    @Override
    public int contarDoVendedor(UUID vendedorId) {
        return jdbc.sql("SELECT count(*) FROM anuncio WHERE vendedor_id = :vendedor")
                .param("vendedor", vendedorId).query(Integer.class).single();
    }

    @Override
    public Map<UUID, List<Anuncio>> ativosDosVendedores(Collection<UUID> vendedores, Pagina pagina) {
        String sql = """
                SELECT %s FROM (
                    SELECT anuncio.*, row_number() OVER (PARTITION BY vendedor_id
                                                         ORDER BY publicado_em DESC, id DESC) AS posicao
                    FROM anuncio
                    WHERE vendedor_id IN (:vendedores) AND status = 'ATIVO' %s
                ) AS numerados
                WHERE posicao <= :limite ORDER BY publicado_em DESC, id DESC
                """.formatted(COLUNAS, depoisDe(pagina));
        return cursor(jdbc.sql(sql).param("vendedores", vendedores).param("limite", pagina.limite()), pagina)
                .query(AnuncioRepository::ler).list().stream()
                .collect(Collectors.groupingBy(Anuncio::vendedorId));
    }

    @Override
    public Map<UUID, Integer> contarAtivos(Collection<UUID> vendedores) {
        Map<UUID, Integer> totais = new HashMap<>();
        jdbc.sql("""
                SELECT vendedor_id, count(*) AS total FROM anuncio
                WHERE vendedor_id IN (:vendedores) AND status = 'ATIVO' GROUP BY vendedor_id
                """).param("vendedores", vendedores)
                .query(linha -> {
                    totais.put(linha.getObject("vendedor_id", UUID.class), linha.getInt("total"));
                });
        return totais;
    }

    @Override
    public Map<UUID, List<AlteracaoDePreco>> historicos(Collection<UUID> anuncios) {
        return jdbc.sql("""
                SELECT anuncio_id, preco_anterior, preco_novo, alterado_em FROM historico_preco
                WHERE anuncio_id IN (:anuncios) ORDER BY id DESC
                """).param("anuncios", anuncios)
                .query((linha, numero) -> new AlteracaoDePreco(linha.getObject("anuncio_id", UUID.class),
                        linha.getBigDecimal("preco_anterior"), linha.getBigDecimal("preco_novo"),
                        instante(linha, "alterado_em")))
                .list().stream().collect(Collectors.groupingBy(AlteracaoDePreco::anuncioId));
    }

    @Override
    public void somarVisualizacao(UUID id) {
        jdbc.sql("UPDATE anuncio SET visualizacoes = visualizacoes + 1 WHERE id = :id").param("id", id).update();
    }

    @Override
    public void travarVendedor(UUID vendedorId) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(:vendedor, 0))")
                .param("vendedor", vendedorId.toString()).query(linha -> { });
    }

    @Override
    public Optional<Anuncio> travar(UUID id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM anuncio WHERE id = :id FOR UPDATE")
                .param("id", id).query(AnuncioRepository::ler).optional();
    }

    @Override
    public void inserir(Anuncio anuncio, String placa) {
        jdbc.sql("""
                INSERT INTO anuncio (id, vendedor_id, codigo_fipe, titulo, marca, modelo, preco, ano, quilometragem,
                                     cambio, cidade, opcionais, placa_cifrada, final_placa, status, publicado_em)
                VALUES (:id, :vendedor, :fipe, :titulo, :marca, :modelo, :preco, :ano, :km,
                        :cambio, :cidade, :opcionais::text[], :placa, :final, :status, :publicado)
                """)
                .param("id", anuncio.id()).param("vendedor", anuncio.vendedorId())
                .param("fipe", anuncio.codigoFipe()).param("titulo", anuncio.titulo())
                .param("marca", anuncio.marca()).param("modelo", anuncio.modelo())
                .param("preco", anuncio.preco()).param("ano", anuncio.ano()).param("km", anuncio.quilometragem())
                .param("cambio", anuncio.cambio().name()).param("cidade", anuncio.cidade())
                .param("opcionais", VetorDeTexto.literal(anuncio.opcionais()))
                .param("placa", cifrador.cifrar(placa)).param("final", anuncio.finalPlaca())
                .param("status", anuncio.status().name()).param("publicado", noBanco(anuncio.publicadoEm()))
                .update();
    }

    @Override
    public void mudarPreco(UUID id, BigDecimal anterior, BigDecimal novo, Instant quando) {
        jdbc.sql("UPDATE anuncio SET preco = :novo WHERE id = :id").param("novo", novo).param("id", id).update();
        jdbc.sql("""
                INSERT INTO historico_preco (anuncio_id, preco_anterior, preco_novo, alterado_em)
                VALUES (:id, :anterior, :novo, :quando)
                """).param("id", id).param("anterior", anterior).param("novo", novo)
                .param("quando", noBanco(quando)).update();
    }

    @Override
    public void mudarStatus(UUID id, StatusAnuncio status) {
        jdbc.sql("UPDATE anuncio SET status = :status WHERE id = :id")
                .param("status", status.name()).param("id", id).update();
    }

    @Override
    public void publicarRascunho(UUID id, Instant quando) {
        jdbc.sql("UPDATE anuncio SET status = 'ATIVO', publicado_em = :quando WHERE id = :id")
                .param("quando", noBanco(quando)).param("id", id).update();
    }

    private List<Anuncio> paginar(String condicao, Map<String, ?> parametros, Pagina pagina) {
        String sql = "SELECT " + COLUNAS + " FROM anuncio " + condicao + depoisDe(pagina)
                + " ORDER BY publicado_em DESC, id DESC LIMIT :limite";
        return cursor(jdbc.sql(sql).params(parametros).param("limite", pagina.limite()), pagina)
                .query(AnuncioRepository::ler).list();
    }

    private static String depoisDe(Pagina pagina) {
        return pagina.depoisDe() == null ? "" : " AND (publicado_em, id) < (:instanteDoCursor, :idDoCursor) ";
    }

    private static StatementSpec cursor(StatementSpec consulta, Pagina pagina) {
        Cursor cursor = pagina.depoisDe();
        return cursor == null ? consulta
                : consulta.param("instanteDoCursor", noBanco(cursor.instante())).param("idDoCursor", cursor.id());
    }

    private static Anuncio ler(ResultSet linha, int numero) throws SQLException {
        return new Anuncio(
                linha.getObject("id", UUID.class),
                linha.getObject("vendedor_id", UUID.class),
                linha.getString("codigo_fipe"),
                linha.getString("titulo"),
                linha.getString("marca"),
                linha.getString("modelo"),
                linha.getBigDecimal("preco"),
                linha.getInt("ano"),
                linha.getInt("quilometragem"),
                Cambio.valueOf(linha.getString("cambio")),
                linha.getString("cidade"),
                Arrays.asList((String[]) linha.getArray("opcionais").getArray()),
                linha.getInt("final_placa"),
                StatusAnuncio.valueOf(linha.getString("status")),
                linha.getInt("visualizacoes"),
                instante(linha, "publicado_em"));
    }

    private static Instant instante(ResultSet linha, String coluna) throws SQLException {
        return linha.getObject(coluna, OffsetDateTime.class).toInstant();
    }

    private static OffsetDateTime noBanco(Instant instante) {
        return instante.atOffset(ZoneOffset.UTC);
    }
}
