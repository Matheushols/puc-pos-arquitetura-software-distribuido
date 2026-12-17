package br.pucminas.rotaviva.monitoramento.persistencia;

import java.sql.Array;
import java.sql.Timestamp;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.rotaviva.monitoramento.regras.EstadoDesvio;

@Repository
public class AvaliacaoRepository {

    private final JdbcClient jdbc;

    public AvaliacaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public AvaliacaoVeiculo de(int veiculoId) {
        return jdbc.sql("SELECT * FROM avaliacao_veiculo WHERE veiculo_id = ?").param(veiculoId)
                .query((linha, n) -> new AvaliacaoVeiculo(
                        linha.getTimestamp("ultimo_instante").toInstant(),
                        linha.getBoolean("ultima_ignicao"),
                        new EstadoDesvio(linha.getInt("fora_seguidas"), linha.getBoolean("em_desvio")),
                        areas(linha.getArray("areas_dentro"))))
                .optional()
                .orElseGet(AvaliacaoVeiculo::inicial);
    }

    public void salvar(int veiculoId, AvaliacaoVeiculo avaliacao) {
        jdbc.sql("""
                INSERT INTO avaliacao_veiculo (veiculo_id, ultimo_instante, ultima_ignicao, fora_seguidas, em_desvio,
                                               areas_dentro)
                VALUES (?, ?, ?, ?, ?, ?::uuid[])
                ON CONFLICT (veiculo_id) DO UPDATE SET
                    ultimo_instante = EXCLUDED.ultimo_instante, ultima_ignicao = EXCLUDED.ultima_ignicao,
                    fora_seguidas = EXCLUDED.fora_seguidas, em_desvio = EXCLUDED.em_desvio,
                    areas_dentro = EXCLUDED.areas_dentro""")
                .params(veiculoId, Timestamp.from(avaliacao.ultimoInstante()), avaliacao.ultimaIgnicao(),
                        avaliacao.desvio().foraSeguidas(), avaliacao.desvio().emDesvio(),
                        avaliacao.areasDentro().stream().map(UUID::toString).toArray(String[]::new))
                .update();
    }

    /** Reception time (recebida_ms) of the last position evaluated: where AcompanharFrota resumes. */
    public long cursor() {
        return jdbc.sql("SELECT desde_ms FROM cursor_frota WHERE id = 1").query(Long.class).single();
    }

    public void avancarCursor(long recebidaMs) {
        jdbc.sql("UPDATE cursor_frota SET desde_ms = GREATEST(desde_ms, ?) WHERE id = 1").param(recebidaMs).update();
    }

    private static Set<UUID> areas(Array valores) throws java.sql.SQLException {
        if (valores == null) {
            return Set.of();
        }
        Object[] ids = (Object[]) valores.getArray();
        java.util.HashSet<UUID> areas = new java.util.HashSet<>();
        for (Object id : ids) {
            areas.add(id instanceof UUID uuid ? uuid : UUID.fromString(id.toString()));
        }
        return Set.copyOf(areas);
    }
}
