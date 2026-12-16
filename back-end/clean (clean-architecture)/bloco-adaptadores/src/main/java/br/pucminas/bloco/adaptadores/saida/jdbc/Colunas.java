package br.pucminas.bloco.adaptadores.saida.jdbc;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Conversions between columns and the values of the entities, in one place. */
final class Colunas {

    private Colunas() {
    }

    static Dinheiro dinheiro(ResultSet rs, String coluna) throws SQLException {
        BigDecimal valor = rs.getBigDecimal(coluna);
        return valor == null ? null : Dinheiro.de(valor);
    }

    static BigDecimal valor(Dinheiro dinheiro) {
        return dinheiro == null ? null : dinheiro.valor();
    }

    static Competencia competencia(ResultSet rs, String coluna) throws SQLException {
        return Competencia.de(rs.getString(coluna));
    }

    static UUID uuid(ResultSet rs, String coluna) throws SQLException {
        return rs.getObject(coluna, UUID.class);
    }

    static LocalDate data(ResultSet rs, String coluna) throws SQLException {
        return rs.getObject(coluna, LocalDate.class);
    }

    static Instant instante(ResultSet rs, String coluna) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(coluna);
        return timestamp == null ? null : timestamp.toInstant();
    }

    static Timestamp timestamp(Instant instante) {
        return instante == null ? null : Timestamp.from(instante);
    }
}
