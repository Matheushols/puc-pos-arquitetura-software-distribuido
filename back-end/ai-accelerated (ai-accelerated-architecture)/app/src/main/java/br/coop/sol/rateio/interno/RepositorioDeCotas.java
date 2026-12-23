package br.coop.sol.rateio.interno;

import br.coop.sol.rateio.Cota;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeCotas {

    private final JdbcClient jdbc;
    private final JdbcTemplate emLote;

    RepositorioDeCotas(JdbcClient jdbc, JdbcTemplate emLote) {
        this.jdbc = jdbc;
        this.emLote = emLote;
    }

    /** One change of quotas at a time per plant, until the end of the transaction. */
    public void travar(UUID usinaId) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))").param(usinaId.toString())
                .query((linha, numero) -> true).single();
    }

    public BigDecimal maiorSomaDesde(UUID usinaId, YearMonth ciclo) {
        return jdbc.sql("SELECT rateio.maior_soma_desde(?, ?)").params(usinaId, ciclo.atDay(1))
                .query(BigDecimal.class).single();
    }

    /** A single statement, so the total of the plant is checked once by the trigger, with every row in place. */
    public void gravar(UUID usinaId, List<Cota> cotas) {
        emLote.update(conexao -> {
            var comando = conexao.prepareStatement("""
                    INSERT INTO rateio.cota (usina_id, numero_uc, vigente_desde, percentual)
                    SELECT ?, nova.numero_uc, nova.vigente_desde, nova.percentual
                    FROM unnest(?, ?, ?) AS nova (numero_uc, vigente_desde, percentual)""");
            comando.setObject(1, usinaId);
            comando.setArray(2, conexao.createArrayOf("varchar", cotas.stream().map(Cota::numeroUc).toArray()));
            comando.setArray(3, conexao.createArrayOf("date",
                    cotas.stream().map(Cota::vigenteDesde).map(LocalDate::toString).toArray()));
            comando.setArray(4, conexao.createArrayOf("numeric", cotas.stream().map(Cota::percentual).toArray()));
            return comando;
        });
    }

    public List<Cota> emVigor(UUID usinaId, YearMonth ciclo) {
        return jdbc.sql("SELECT * FROM rateio.cotas_em(?, ?) ORDER BY numero_uc").params(usinaId, ciclo.atDay(1))
                .query(Cota.class).list();
    }

    public Optional<YearMonth> ultimoCicloEnviado(UUID usinaId) {
        return jdbc.sql("""
                        SELECT ciclo FROM rateio.lista_rateio
                        WHERE usina_id = ? AND enviada_em IS NOT NULL ORDER BY ciclo DESC LIMIT 1""")
                .param(usinaId).query(String.class).optional().map(YearMonth::parse);
    }
}
