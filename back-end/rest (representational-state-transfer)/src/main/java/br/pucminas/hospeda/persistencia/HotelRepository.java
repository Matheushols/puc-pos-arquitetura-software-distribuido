package br.pucminas.hospeda.persistencia;

import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.TipoQuarto;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Repository
public class HotelRepository {

    private static final RowMapper<Hotel> HOTEL = (rs, n) -> new Hotel(rs.getString("id"), rs.getString("nome"),
            rs.getString("cidade"), rs.getString("uf"), ZoneId.of(rs.getString("fuso")),
            rs.getBigDecimal("taxa_servico_pct"), rs.getInt("dias_cancelamento_gratis"));

    private static final RowMapper<TipoQuarto> TIPO = (rs, n) -> new TipoQuarto(rs.getString("hotel_id"),
            rs.getString("codigo"), rs.getString("nome"), rs.getInt("capacidade_adultos"), rs.getInt("quantidade"));

    private final JdbcClient jdbc;

    HotelRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Hotel> buscar(String id) {
        return jdbc.sql("SELECT * FROM hotel WHERE id = ?").param(id).query(HOTEL).optional();
    }

    /** Cursor pagination (section 12): the page after {@code depoisDe}, ordered by id. */
    public List<Hotel> listar(String cidade, String depoisDe, int limite) {
        return jdbc.sql("""
                        SELECT * FROM hotel
                         WHERE (CAST(:cidade AS varchar) IS NULL OR lower(cidade) = lower(:cidade))
                           AND (CAST(:depoisDe AS varchar) IS NULL OR id > :depoisDe)
                         ORDER BY id
                         LIMIT :limite""")
                .param("cidade", cidade)
                .param("depoisDe", depoisDe)
                .param("limite", limite)
                .query(HOTEL).list();
    }

    public void atualizar(Hotel hotel) {
        jdbc.sql("""
                        UPDATE hotel SET nome = ?, cidade = ?, uf = ?, fuso = ?, taxa_servico_pct = ?,
                               dias_cancelamento_gratis = ?
                         WHERE id = ?""")
                .params(hotel.nome(), hotel.cidade(), hotel.uf(), hotel.fuso().getId(), hotel.taxaServicoPct(),
                        hotel.diasCancelamentoGratis(), hotel.id())
                .update();
    }

    public List<TipoQuarto> tipos(String hotelId) {
        return jdbc.sql("SELECT * FROM tipo_quarto WHERE hotel_id = ? ORDER BY codigo").param(hotelId)
                .query(TIPO).list();
    }

    public Optional<TipoQuarto> tipo(String hotelId, String codigo) {
        return jdbc.sql("SELECT * FROM tipo_quarto WHERE hotel_id = ? AND codigo = ?").params(hotelId, codigo)
                .query(TIPO).optional();
    }

    public void salvarTipo(TipoQuarto tipo) {
        jdbc.sql("""
                        INSERT INTO tipo_quarto (hotel_id, codigo, nome, capacidade_adultos, quantidade)
                        VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT (hotel_id, codigo) DO UPDATE
                           SET nome = excluded.nome, capacidade_adultos = excluded.capacidade_adultos,
                               quantidade = excluded.quantidade""")
                .params(tipo.hotelId(), tipo.codigo(), tipo.nome(), tipo.capacidadeAdultos(), tipo.quantidade())
                .update();
    }
}
