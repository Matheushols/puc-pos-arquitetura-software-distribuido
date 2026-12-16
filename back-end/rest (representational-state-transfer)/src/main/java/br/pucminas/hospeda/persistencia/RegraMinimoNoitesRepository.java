package br.pucminas.hospeda.persistencia;

import br.pucminas.hospeda.dominio.RegraMinimoNoites;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class RegraMinimoNoitesRepository {

    private final JdbcClient jdbc;

    RegraMinimoNoitesRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<RegraMinimoNoites> doHotel(String hotelId) {
        return jdbc.sql("SELECT id, inicio, fim, minimo FROM regra_minimo_noites WHERE hotel_id = ? ORDER BY inicio")
                .param(hotelId)
                .query((rs, n) -> new RegraMinimoNoites(rs.getLong("id"), rs.getObject("inicio", LocalDate.class),
                        rs.getObject("fim", LocalDate.class), rs.getInt("minimo")))
                .list();
    }

    public RegraMinimoNoites criar(String hotelId, LocalDate inicio, LocalDate fim, int minimo) {
        Long id = jdbc.sql("INSERT INTO regra_minimo_noites (hotel_id, inicio, fim, minimo) VALUES (?, ?, ?, ?) "
                        + "RETURNING id")
                .params(hotelId, inicio, fim, minimo)
                .query(Long.class).single();
        return new RegraMinimoNoites(id, inicio, fim, minimo);
    }

    public boolean remover(String hotelId, long id) {
        return jdbc.sql("DELETE FROM regra_minimo_noites WHERE hotel_id = ? AND id = ?").params(hotelId, id)
                .update() == 1;
    }
}
