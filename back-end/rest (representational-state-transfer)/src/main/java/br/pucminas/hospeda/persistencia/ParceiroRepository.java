package br.pucminas.hospeda.persistencia;

import br.pucminas.hospeda.dominio.Parceiro;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class ParceiroRepository {

    private final JdbcClient jdbc;

    ParceiroRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Parceiro> buscar(String id) {
        return jdbc.sql("SELECT * FROM parceiro WHERE id = ?").param(id)
                .query((rs, n) -> new Parceiro(rs.getString("id"), rs.getString("nome"),
                        Parceiro.TipoConsumidor.valueOf(rs.getString("tipo")), rs.getString("plano"),
                        rs.getString("email"), rs.getString("hotel_id")))
                .optional();
    }
}
