package br.pucminas.martelo.persistencia;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;

/** The auction of section 16, with the users of martelo-realm.json. In Java because the documents are encrypted. */
@Component
@ConditionalOnProperty("martelo.exemplo")
class R__Leilao_de_exemplo extends BaseJavaMigration {

    private static final UUID LEILAO = UUID.fromString("9a100000-0000-4000-8000-000000000001");

    private final Cifrador cifrador;

    R__Leilao_de_exemplo(Cifrador cifrador) {
        this.cifrador = cifrador;
    }

    @Override
    public void migrate(Context contexto) {
        JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(contexto.getConnection(), true));
        jdbc.update("""
                INSERT INTO leilao (id, codigo, nome, inicio, comissao_percentual, status)
                VALUES (?, 'le_9a1', 'Leilão Nelore de Primavera', ?, 5.00, 'AGENDADO') ON CONFLICT DO NOTHING
                """, LEILAO, Timestamp.from(Instant.parse("2027-03-13T23:00:00Z")));
        incluirLote(jdbc, 13, "25 garrotes nelore, 12 a 14 meses", 25, "2400.00");
        incluirLote(jdbc, 14, "30 novilhas nelore, 18 a 20 meses", 30, "2800.00");
        incluirLote(jdbc, 15, "20 vacas nelore prenhes", 20, "3600.00");
        incluirComprador(jdbc, 1, "Antônio Ferreira", "Uberaba/MG", "11111111111", "150000.00");
        incluirComprador(jdbc, 2, "Beatriz Prado", "Goiânia/GO", "22222222222", "120000.00");
        incluirComprador(jdbc, 3, "Carlos Duarte", "Campo Grande/MS", "33333333333", "105000.00");
    }

    private static void incluirLote(JdbcTemplate jdbc, int numero, String descricao, int cabecas, String inicial) {
        jdbc.update("""
                INSERT INTO lote (id, leilao_id, numero, descricao, quantidade_cabecas, lance_inicial, incremento,
                                  duracao_ms, status)
                VALUES (?, ?, ?, ?, ?, ?, 50.00, 120000, 'AGUARDANDO') ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), LEILAO, numero, descricao, cabecas, new BigDecimal(inicial));
    }

    private void incluirComprador(JdbcTemplate jdbc, int numero, String nome, String cidade, String documento,
                                  String limite) {
        UUID usuario = UUID.fromString("10000000-0000-4000-8000-00000000000" + numero);
        jdbc.update("""
                INSERT INTO comprador (id, usuario_keycloak, nome, documento_cifrado, cidade_uf)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), usuario, nome, cifrador.cifrar(documento), cidade);
        jdbc.update("""
                INSERT INTO habilitacao (comprador_id, leilao_id, limite_credito, status, aprovada_por)
                SELECT id, ?, ?, 'APROVADA', 'exemplo' FROM comprador WHERE usuario_keycloak = ?
                ON CONFLICT DO NOTHING
                """, LEILAO, new BigDecimal(limite), usuario);
    }
}
