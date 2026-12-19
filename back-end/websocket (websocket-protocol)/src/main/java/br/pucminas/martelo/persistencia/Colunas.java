package br.pucminas.martelo.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** Conversions between JDBC and java.time. */
final class Colunas {

    private Colunas() {
    }

    static OffsetDateTime noBanco(Instant instante) {
        return instante == null ? null : instante.atOffset(ZoneOffset.UTC);
    }

    static Instant instante(ResultSet linha, String coluna) throws SQLException {
        OffsetDateTime valor = linha.getObject(coluna, OffsetDateTime.class);
        return valor == null ? null : valor.toInstant();
    }

    static UUID uuid(ResultSet linha, String coluna) throws SQLException {
        return linha.getObject(coluna, UUID.class);
    }
}
