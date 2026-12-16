package br.pucminas.hospeda.persistencia;

import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.NoiteInventario;
import br.pucminas.hospeda.dominio.Tarifa;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Inventory and rates per room type and night (RN01, RN03). */
@Repository
public class InventarioRepository {

    private static final RowMapper<NoiteInventario> NOITE = (rs, n) -> new NoiteInventario(
            rs.getObject("noite", LocalDate.class), rs.getInt("total"), rs.getInt("vendidos"),
            rs.getBoolean("vendas_fechadas"));

    private final JdbcClient jdbc;

    InventarioRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Section 10.4: takes one unit of every night of the stay in a single statement. Two requests for the last
     * unit compete for the same rows: the second one waits for the first lock, re-reads {@code vendidos < total}
     * with the new value and does not touch the row. Returns how many nights were taken.
     */
    public int consumir(String hotelId, String tipo, Estadia estadia) {
        return jdbc.sql("""
                        UPDATE inventario
                           SET vendidos = vendidos + 1
                         WHERE hotel_id = ? AND tipo = ?
                           AND noite >= ? AND noite < ?
                           AND vendidos < total
                           AND NOT vendas_fechadas""")
                .params(hotelId, tipo, estadia.chegada(), estadia.saida())
                .update();
    }

    /** Gives the units of a cancelled booking back to every night of it. */
    public void liberar(String hotelId, String tipo, Estadia estadia) {
        jdbc.sql("""
                        UPDATE inventario SET vendidos = vendidos - 1
                         WHERE hotel_id = ? AND tipo = ? AND noite >= ? AND noite < ?""")
                .params(hotelId, tipo, estadia.chegada(), estadia.saida())
                .update();
    }

    public Map<String, List<NoiteInventario>> noitesPorTipo(String hotelId, Estadia estadia) {
        return jdbc.sql("""
                        SELECT tipo, noite, total, vendidos, vendas_fechadas FROM inventario
                         WHERE hotel_id = ? AND noite >= ? AND noite < ?
                         ORDER BY tipo, noite""")
                .params(hotelId, estadia.chegada(), estadia.saida())
                .query((rs, n) -> Map.entry(rs.getString("tipo"), NOITE.mapRow(rs, n))).list().stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    public Map<String, List<Tarifa>> tarifasPorTipo(String hotelId, Estadia estadia) {
        return jdbc.sql("""
                        SELECT tipo, noite, valor FROM tarifa
                         WHERE hotel_id = ? AND noite >= ? AND noite < ?
                         ORDER BY tipo, noite""")
                .params(hotelId, estadia.chegada(), estadia.saida())
                .query((rs, n) -> Map.entry(rs.getString("tipo"),
                        new Tarifa(rs.getObject("noite", LocalDate.class), rs.getBigDecimal("valor"))))
                .list().stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    /** Creates the missing nights of a period with the room type's quantity, and sets their rate. */
    public void definirTarifa(String hotelId, String tipo, LocalDate de, LocalDate ate, BigDecimal valor) {
        jdbc.sql("""
                        INSERT INTO inventario (hotel_id, tipo, noite, total)
                        SELECT t.hotel_id, t.codigo, noite::date, t.quantidade
                          FROM tipo_quarto t
                         CROSS JOIN generate_series(CAST(? AS date), CAST(? AS date), interval '1 day') AS noite
                         WHERE t.hotel_id = ? AND t.codigo = ?
                        ON CONFLICT DO NOTHING""")
                .params(de, ate, hotelId, tipo)
                .update();
        jdbc.sql("""
                        INSERT INTO tarifa (hotel_id, tipo, noite, valor)
                        SELECT ?, ?, noite::date, ?
                          FROM generate_series(CAST(? AS date), CAST(? AS date), interval '1 day') AS noite
                        ON CONFLICT (hotel_id, tipo, noite) DO UPDATE SET valor = excluded.valor""")
                .params(hotelId, tipo, valor, de, ate)
                .update();
    }

    /** Opens or closes sales of the nights of a period. */
    public int definirVendasFechadas(String hotelId, String tipo, LocalDate de, LocalDate ate, boolean fechadas) {
        return jdbc.sql("""
                        UPDATE inventario SET vendas_fechadas = ?
                         WHERE hotel_id = ? AND tipo = ? AND noite BETWEEN ? AND ?""")
                .params(fechadas, hotelId, tipo, de, ate)
                .update();
    }

    /**
     * A new room count for the nights from {@code aPartirDe}. The CHECK of the table refuses a total below the
     * units already sold; this method reports how many nights would break it instead.
     */
    public int noitesComMaisVendidosQue(String hotelId, String tipo, LocalDate aPartirDe, int quantidade) {
        return jdbc.sql("""
                        SELECT count(*) FROM inventario
                         WHERE hotel_id = ? AND tipo = ? AND noite >= ? AND vendidos > ?""")
                .params(hotelId, tipo, aPartirDe, quantidade)
                .query(Integer.class).single();
    }

    public void ajustarTotal(String hotelId, String tipo, LocalDate aPartirDe, int quantidade) {
        jdbc.sql("UPDATE inventario SET total = ? WHERE hotel_id = ? AND tipo = ? AND noite >= ?")
                .params(quantidade, hotelId, tipo, aPartirDe)
                .update();
    }
}
