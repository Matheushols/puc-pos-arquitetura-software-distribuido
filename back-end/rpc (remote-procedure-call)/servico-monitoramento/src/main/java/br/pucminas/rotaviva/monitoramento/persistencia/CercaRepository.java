package br.pucminas.rotaviva.monitoramento.persistencia;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.rotaviva.monitoramento.v1.Area;
import br.pucminas.rotaviva.monitoramento.v1.Cerca;
import br.pucminas.rotaviva.monitoramento.v1.Coordenada;
import br.pucminas.rotaviva.monitoramento.v1.Corredor;
import br.pucminas.rotaviva.monitoramento.v1.TipoArea;

/** Fences in PostGIS geography: distances in meters on the spheroid (section 8.5). */
@Repository
public class CercaRepository {

    private static final double MICROGRAUS = 1_000_000.0;
    private static final String PONTO = "ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography";

    /** Distance from a position to the vehicle's active route fence. */
    public record DistanciaAoCorredor(UUID cercaId, double distanciaM, int metadeLarguraM) {
    }

    public record AreaAtiva(UUID id, String nome, TipoArea tipo) {
    }

    private final JdbcClient jdbc;

    public CercaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<DistanciaAoCorredor> distanciaAoCorredor(int veiculoId, int latitudeE6, int longitudeE6) {
        return jdbc.sql("SELECT id, metade_largura_m, ST_Distance(trajeto, " + PONTO + ") AS distancia"
                + " FROM cerca_rota WHERE veiculo_id = :veiculo AND ativa")
                .param("veiculo", veiculoId)
                .param("longitude", longitudeE6 / MICROGRAUS)
                .param("latitude", latitudeE6 / MICROGRAUS)
                .query((linha, n) -> new DistanciaAoCorredor(linha.getObject("id", UUID.class),
                        linha.getDouble("distancia"), linha.getInt("metade_largura_m")))
                .optional();
    }

    public Map<UUID, AreaAtiva> areasQueContem(int latitudeE6, int longitudeE6) {
        Map<UUID, AreaAtiva> areas = new HashMap<>();
        jdbc.sql("SELECT id, nome, tipo FROM cerca_area WHERE ativa AND ST_Covers(area, " + PONTO + ")")
                .param("longitude", longitudeE6 / MICROGRAUS)
                .param("latitude", latitudeE6 / MICROGRAUS)
                .query((linha, n) -> new AreaAtiva(linha.getObject("id", UUID.class), linha.getString("nome"),
                        TipoArea.valueOf(linha.getString("tipo"))))
                .list()
                .forEach(area -> areas.put(area.id(), area));
        return areas;
    }

    public Optional<AreaAtiva> area(UUID id) {
        return jdbc.sql("SELECT id, nome, tipo FROM cerca_area WHERE id = ?").param(id)
                .query((linha, n) -> new AreaAtiva(id, linha.getString("nome"), TipoArea.valueOf(linha.getString("tipo"))))
                .optional();
    }

    public boolean nomeEmUso(String nome) {
        // removed fences stay in the table, inactive; their names are free again
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM cerca_rota WHERE nome = :nome AND ativa UNION ALL"
                + " SELECT 1 FROM cerca_area WHERE nome = :nome AND ativa)")
                .param("nome", nome).query(Boolean.class).single();
    }

    public boolean temCorredorAtivo(int veiculoId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM cerca_rota WHERE veiculo_id = ? AND ativa)")
                .param(veiculoId).query(Boolean.class).single();
    }

    /** @return why the polygon is invalid (self-intersection...), or empty when it is valid */
    public Optional<String> problemaNoPoligono(List<Coordenada> vertices) {
        String motivo = jdbc.sql("SELECT ST_IsValidReason(ST_GeomFromEWKT(?))")
                .param(Wkt.poligono(vertices)).query(String.class).single();
        return "Valid Geometry".equals(motivo) ? Optional.empty() : Optional.of(motivo);
    }

    public Cerca inserirCorredor(String nome, Corredor corredor, int metadeLarguraM, String autor, Instant quando) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO cerca_rota (id, nome, veiculo_id, trajeto, metade_largura_m, criada_por, criada_em)
                VALUES (?, ?, ?, ST_GeogFromText(?), ?, ?, ?)""")
                .params(id, nome, corredor.getVeiculoId(), Wkt.linha(corredor.getTrajetoList()), metadeLarguraM,
                        autor, Timestamp.from(quando))
                .update();
        return porId(id).orElseThrow();
    }

    public Cerca inserirArea(String nome, Area area, String autor, Instant quando) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO cerca_area (id, nome, tipo, area, criada_por, criada_em)
                VALUES (?, ?, ?, ST_GeogFromText(?), ?, ?)""")
                .params(id, nome, area.getTipo().name(), Wkt.poligono(area.getVerticesList()), autor,
                        Timestamp.from(quando))
                .update();
        return porId(id).orElseThrow();
    }

    public Optional<Cerca> porId(UUID id) {
        return jdbc.sql(CONSULTA_DAS_CERCAS + " WHERE id = ?").param(id).query(this::cerca).optional();
    }

    /** Active fences: the vehicle's route fence, or every fence when the vehicle is zero. */
    public List<Cerca> ativas(int veiculoId) {
        String filtro = veiculoId == 0 ? " WHERE ativa" : " WHERE ativa AND veiculo_id = ?";
        var consulta = jdbc.sql(CONSULTA_DAS_CERCAS + filtro + " ORDER BY nome");
        return (veiculoId == 0 ? consulta : consulta.param(veiculoId)).query(this::cerca).list();
    }

    /** RN07: arrival at or departure from a BASE area. */
    public void registrarPassagem(int veiculoId, UUID areaId, String sentido, Instant quando) {
        jdbc.sql("""
                INSERT INTO passagem_base (veiculo_id, cerca_area_id, sentido, instante) VALUES (?, ?, ?, ?)
                ON CONFLICT DO NOTHING""")
                .params(veiculoId, areaId, sentido, Timestamp.from(quando))
                .update();
    }

    public void desativar(UUID id) {
        jdbc.sql("UPDATE cerca_rota SET ativa = false WHERE id = ?").param(id).update();
        jdbc.sql("UPDATE cerca_area SET ativa = false WHERE id = ?").param(id).update();
    }

    private static final String CONSULTA_DAS_CERCAS = """
            SELECT * FROM (
                SELECT id, nome, 'ROTA' AS forma, veiculo_id, ST_AsText(trajeto::geometry) AS geometria,
                       metade_largura_m, NULL AS tipo, ativa FROM cerca_rota
                UNION ALL
                SELECT id, nome, 'AREA', NULL, ST_AsText(area::geometry), NULL, tipo, ativa FROM cerca_area
            ) cercas""";

    private Cerca cerca(java.sql.ResultSet linha, int n) throws java.sql.SQLException {
        Cerca.Builder cerca = Cerca.newBuilder()
                .setId(linha.getString("id"))
                .setNome(linha.getString("nome"))
                .setAtiva(linha.getBoolean("ativa"));
        List<Coordenada> pontos = Wkt.coordenadasDe(linha.getString("geometria"));
        if ("ROTA".equals(linha.getString("forma"))) {
            cerca.setCorredor(Corredor.newBuilder()
                    .setVeiculoId(linha.getInt("veiculo_id"))
                    .addAllTrajeto(pontos)
                    .setMetadeLarguraM(linha.getInt("metade_largura_m")));
        } else {
            cerca.setArea(Area.newBuilder().setTipo(TipoArea.valueOf(linha.getString("tipo"))).addAllVertices(pontos));
        }
        return cerca.build();
    }
}
