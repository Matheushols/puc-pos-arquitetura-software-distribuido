package br.pucminas.rotaviva.ingestao.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.rotaviva.telemetria.v1.Posicao;

@Repository
public class PosicaoRepository {

    private static final double MICROGRAUS = 1_000_000.0;
    private static final String COLUNAS = """
            veiculo_id, instante, ST_Y(local::geometry) AS latitude, ST_X(local::geometry) AS longitude,
            velocidade_kmh, rumo_graus, ignicao, odometro_m, recebida_em""";
    private static final RowMapper<Posicao> POSICAO = PosicaoRepository::posicao;
    private static final int LOTE_DE_LEITURA = 1_000;

    private final JdbcClient jdbc;
    private final JdbcTemplate template;

    public PosicaoRepository(JdbcClient jdbc, JdbcTemplate template) {
        this.jdbc = jdbc;
        this.template = template;
    }

    /** RN02: @return false when the (vehicle, instant) position was already stored */
    public boolean inserir(Posicao posicao, Instant recebidaEm) {
        int linhas = jdbc.sql("""
                INSERT INTO posicao (veiculo_id, instante, local, velocidade_kmh, rumo_graus, ignicao, odometro_m,
                                     recebida_em)
                VALUES (:veiculo, :instante, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
                        :velocidade, :rumo, :ignicao, :odometro, :recebida)
                ON CONFLICT (veiculo_id, instante) DO NOTHING""")
                .param("veiculo", posicao.getVeiculoId())
                .param("instante", Timestamp.from(Instant.ofEpochMilli(posicao.getInstanteMs())))
                .param("longitude", posicao.getLongitudeE6() / MICROGRAUS)
                .param("latitude", posicao.getLatitudeE6() / MICROGRAUS)
                .param("velocidade", posicao.getVelocidadeKmh())
                .param("rumo", posicao.getRumoGraus())
                .param("ignicao", posicao.getIgnicao())
                .param("odometro", Integer.toUnsignedLong(posicao.getOdometroM()))
                .param("recebida", Timestamp.from(recebidaEm))
                .update();
        return linhas == 1;
    }

    public Optional<Posicao> ultima(int veiculoId) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM posicao WHERE veiculo_id = ? ORDER BY instante DESC LIMIT 1")
                .param(veiculoId).query(POSICAO).optional();
    }

    public List<Posicao> trajeto(int veiculoId, Instant inicio, Instant fim, int maximo) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM posicao"
                + " WHERE veiculo_id = ? AND instante >= ? AND instante <= ? ORDER BY instante LIMIT ?")
                .params(veiculoId, Timestamp.from(inicio), Timestamp.from(fim), maximo)
                .query(POSICAO).list();
    }

    /**
     * Reads, in reception order, everything received from {@code desde} on, without loading it all in memory
     * (AcompanharFrota resuming after a drop, section 8.2).
     */
    public void recebidasDesde(Instant desde, Consumer<Posicao> destino) {
        template.query(conexao -> {
            var comando = conexao.prepareStatement("SELECT " + COLUNAS
                    + " FROM posicao WHERE recebida_em >= ? ORDER BY recebida_em, veiculo_id, instante");
            comando.setFetchSize(LOTE_DE_LEITURA);
            comando.setTimestamp(1, Timestamp.from(desde));
            return comando;
        }, linha -> {
            destino.accept(posicao(linha, 0));
        });
    }

    private static Posicao posicao(ResultSet linha, int numero) throws SQLException {
        return Posicao.newBuilder()
                .setVeiculoId(linha.getInt("veiculo_id"))
                .setInstanteMs(linha.getTimestamp("instante").toInstant().toEpochMilli())
                .setLatitudeE6((int) Math.round(linha.getDouble("latitude") * MICROGRAUS))
                .setLongitudeE6((int) Math.round(linha.getDouble("longitude") * MICROGRAUS))
                .setVelocidadeKmh(linha.getInt("velocidade_kmh"))
                .setRumoGraus(linha.getInt("rumo_graus"))
                .setIgnicao(linha.getBoolean("ignicao"))
                .setOdometroM((int) linha.getLong("odometro_m"))
                .setRecebidaMs(linha.getTimestamp("recebida_em").toInstant().toEpochMilli())
                .build();
    }
}
