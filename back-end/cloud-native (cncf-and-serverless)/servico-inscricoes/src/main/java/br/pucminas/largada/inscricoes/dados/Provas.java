package br.pucminas.largada.inscricoes.dados;

import br.pucminas.largada.inscricoes.dominio.Lote;
import br.pucminas.largada.inscricoes.dominio.ProvaAberta;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** The copy of the races and the counter of places. */
@Repository
public class Provas {

    private final JdbcTemplate jdbc;

    Provas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Copia(UUID id, String nome, Instant largada, Instant aberturaInscricoes, Instant cancelamentoAte, int vagas,
                        List<Lote> lotes, List<CategoriaCopia> categorias) {
    }

    public record CategoriaCopia(String nome, int peitoDe, int peitoAte) {
    }

    /** The publication is final: a repeated event changes nothing. */
    public void guardar(Copia prova) {
        int novas = jdbc.update("""
                INSERT INTO prova (id, nome, largada, abertura, cancelamento_ate, vagas) VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING""", prova.id(), prova.nome(), ts(prova.largada()), ts(prova.aberturaInscricoes()),
                ts(prova.cancelamentoAte()), prova.vagas());
        if (novas == 0) {
            return;
        }
        for (int i = 0; i < prova.lotes().size(); i++) {
            Lote lote = prova.lotes().get(i);
            jdbc.update("INSERT INTO lote (prova_id, ordem, nome, preco, ate, ate_quantidade) VALUES (?, ?, ?, ?, ?, ?)",
                    prova.id(), i, lote.nome(), lote.preco(), ts(lote.ate()), lote.ateQuantidade());
        }
        prova.categorias().forEach(c -> jdbc.update("""
                INSERT INTO categoria (prova_id, nome, peito_de, peito_ate, proximo_peito) VALUES (?, ?, ?, ?, ?)""",
                prova.id(), c.nome(), c.peitoDe(), c.peitoAte(), c.peitoDe()));
    }

    /** The lists are read after the row, never inside its mapper: a nested query would take a second connection. */
    public Optional<ProvaAberta> buscar(UUID id) {
        record Linha(String nome, Instant largada, Instant abertura, Instant cancelamentoAte, int vagas) {
        }
        return jdbc.query("SELECT * FROM prova WHERE id = ?", (linha, n) -> new Linha(linha.getString("nome"),
                        linha.getTimestamp("largada").toInstant(), linha.getTimestamp("abertura").toInstant(),
                        linha.getTimestamp("cancelamento_ate").toInstant(), linha.getInt("vagas")), id)
                .stream().findFirst()
                .map(l -> new ProvaAberta(id, l.nome(), l.largada(), l.abertura(), l.cancelamentoAte(), l.vagas(),
                        lotes(id), categorias(id)));
    }

    private List<Lote> lotes(UUID provaId) {
        return jdbc.query("SELECT * FROM lote WHERE prova_id = ? ORDER BY ordem", (l, n) -> new Lote(l.getString("nome"),
                l.getBigDecimal("preco"), l.getTimestamp("ate") == null ? null : l.getTimestamp("ate").toInstant(),
                (Integer) l.getObject("ate_quantidade")), provaId);
    }

    private List<String> categorias(UUID provaId) {
        return jdbc.queryForList("SELECT nome FROM categoria WHERE prova_id = ? ORDER BY peito_de", String.class, provaId);
    }

    /**
     * Section 8.3: one atomic UPDATE decides the place, however many replicas ask at the same time. A waiting list
     * means the places given back belong to it (RN04), so a newcomer does not take them.
     */
    public OptionalInt reservarVaga(UUID provaId) {
        return umInteiro(jdbc.queryForList("""
                UPDATE prova SET vendidas = vendidas + 1
                 WHERE id = ? AND vendidas < vagas
                   AND NOT EXISTS (SELECT 1 FROM lista_espera WHERE prova_id = ? AND status = 'EM_ESPERA')
                RETURNING vendidas""", Integer.class, provaId, provaId));
    }

    /** The same, for the waiting list itself. */
    public OptionalInt reservarVagaParaEspera(UUID provaId) {
        return umInteiro(jdbc.queryForList(
                "UPDATE prova SET vendidas = vendidas + 1 WHERE id = ? AND vendidas < vagas RETURNING vendidas",
                Integer.class, provaId));
    }

    public void devolverVaga(UUID provaId) {
        jdbc.update("UPDATE prova SET vendidas = vendidas - 1 WHERE id = ?", provaId);
    }

    public int vendidas(UUID provaId) {
        return jdbc.queryForObject("SELECT vendidas FROM prova WHERE id = ?", Integer.class, provaId);
    }

    /** Races with a free place and someone waiting: the moment between a place given back and its offer. */
    public List<UUID> comVagaEEspera() {
        return jdbc.queryForList("""
                SELECT id FROM prova p WHERE vendidas < vagas
                   AND EXISTS (SELECT 1 FROM lista_espera e WHERE e.prova_id = p.id AND e.status = 'EM_ESPERA')""", UUID.class);
    }

    public record Ocupacao(UUID id, String nome, int vagas, int vendidas) {
    }

    public List<Ocupacao> ocupacao(Instant agora) {
        return jdbc.query("SELECT id, nome, vagas, vendidas FROM prova WHERE largada > ?", (l, n) -> new Ocupacao(
                l.getObject("id", UUID.class), l.getString("nome"), l.getInt("vagas"), l.getInt("vendidas")), ts(agora));
    }

    /** RN05: a number given back first, then the next of the range of the category. */
    public int proximoNumero(UUID provaId, String categoria) {
        List<Integer> devolvido = jdbc.queryForList("""
                DELETE FROM numero_livre WHERE (prova_id, numero) = (
                    SELECT prova_id, numero FROM numero_livre WHERE prova_id = ? AND categoria = ?
                     ORDER BY numero LIMIT 1 FOR UPDATE SKIP LOCKED)
                RETURNING numero""", Integer.class, provaId, categoria);
        if (!devolvido.isEmpty()) {
            return devolvido.getFirst();
        }
        return jdbc.queryForObject("""
                UPDATE categoria SET proximo_peito = proximo_peito + 1
                 WHERE prova_id = ? AND nome = ? AND proximo_peito <= peito_ate
                RETURNING proximo_peito - 1""", Integer.class, provaId, categoria);
    }

    public void devolverNumero(UUID provaId, String categoria, int numero) {
        jdbc.update("INSERT INTO numero_livre (prova_id, categoria, numero) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                provaId, categoria, numero);
    }

    private static OptionalInt umInteiro(List<Integer> valores) {
        return valores.isEmpty() ? OptionalInt.empty() : OptionalInt.of(valores.getFirst());
    }

    private static Timestamp ts(Instant instante) {
        return instante == null ? null : Timestamp.from(instante);
    }
}
