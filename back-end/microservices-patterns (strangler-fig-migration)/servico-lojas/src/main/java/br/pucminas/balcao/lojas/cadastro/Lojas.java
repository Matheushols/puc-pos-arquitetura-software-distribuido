package br.pucminas.balcao.lojas.cadastro;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public class Lojas {

    private static final RowMapper<Loja> LOJA = (linha, n) -> new Loja(linha.getInt("id"), linha.getString("nome"),
            linha.getString("cidade_uf"), linha.getBigDecimal("latitude"), linha.getBigDecimal("longitude"),
            linha.getObject("abertura", LocalTime.class), linha.getObject("fechamento", LocalTime.class));

    private final JdbcTemplate jdbc;

    Lojas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Loja> todas() {
        return jdbc.query("SELECT * FROM loja ORDER BY id", LOJA);
    }

    public Optional<Loja> buscar(int id) {
        return jdbc.query("SELECT * FROM loja WHERE id = ?", LOJA, id).stream().findFirst();
    }
}
