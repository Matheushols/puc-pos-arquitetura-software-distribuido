package br.coop.sol.rateio.interno;

import br.coop.sol.plataforma.cifra.Resumo;
import br.coop.sol.rateio.ListaDeRateio;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeListas {

    private final JdbcClient jdbc;

    RepositorioDeListas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void gravar(ListaDeRateio lista, String arquivo, Instant agora) {
        jdbc.sql("""
                        INSERT INTO rateio.lista_rateio (usina_id, ciclo, arquivo, arquivo_hash, unidades, gerada_em)
                        VALUES (?, ?, ?, ?, ?, ?)
                        ON CONFLICT (usina_id, ciclo) DO UPDATE
                            SET arquivo = EXCLUDED.arquivo, arquivo_hash = EXCLUDED.arquivo_hash,
                                unidades = EXCLUDED.unidades, gerada_em = EXCLUDED.gerada_em""")
                .params(lista.usinaId(), lista.ciclo().toString(), arquivo, Resumo.sha256(arquivo),
                        lista.cotas().size(), Timestamp.from(agora))
                .update();
    }

    public Optional<String> arquivo(UUID usinaId, YearMonth ciclo) {
        return jdbc.sql("SELECT arquivo FROM rateio.lista_rateio WHERE usina_id = ? AND ciclo = ?")
                .params(usinaId, ciclo.toString()).query(String.class).optional();
    }

    public void marcarEnviada(UUID usinaId, YearMonth ciclo, Instant agora) {
        jdbc.sql("UPDATE rateio.lista_rateio SET enviada_em = ? WHERE usina_id = ? AND ciclo = ?")
                .params(Timestamp.from(agora), usinaId, ciclo.toString()).update();
    }
}
