package br.pucminas.largada.inscricoes.dados;

import br.pucminas.largada.inscricoes.dominio.Meio;
import br.pucminas.largada.inscricoes.dominio.StatusEspera;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** RN04: in order of arrival. The position is a sequence, so two replicas never give the same one. */
@Repository
public class ListaDeEspera {

    private final JdbcTemplate jdbc;

    ListaDeEspera(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Lugar(UUID id, UUID provaId, String cpfHash, String nomeCifrado, boolean nomePublico, String categoria,
                        Meio meio, Instant ofertaAte, StatusEspera status) {
    }

    public UUID entrar(UUID provaId, String cpfHash, String nomeCifrado, boolean nomePublico, String categoria, Meio meio,
                       Instant agora) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO lista_espera (prova_id, id, cpf_hash, nome_cifrado, nome_publico, categoria, meio, status, criada_em)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'EM_ESPERA', ?)""", provaId, id, cpfHash, nomeCifrado, nomePublico,
                categoria, meio.name(), Timestamp.from(agora));
        return id;
    }

    public boolean temAtivo(UUID provaId, String cpfHash) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM lista_espera WHERE prova_id = ? AND cpf_hash = ?
                                  AND status IN ('EM_ESPERA', 'OFERTADA'))""", Boolean.class, provaId, cpfHash));
    }

    /** How many are still ahead, counting this one: the number the runner sees. */
    public long posicao(UUID id) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM lista_espera e, lista_espera eu
                 WHERE eu.id = ? AND e.prova_id = eu.prova_id AND e.status = 'EM_ESPERA' AND e.posicao <= eu.posicao""",
                Long.class, id);
    }

    public Optional<Lugar> buscar(UUID id) {
        return jdbc.query("SELECT * FROM lista_espera WHERE id = ?", (l, n) -> lugar(l), id).stream().findFirst();
    }

    public Optional<Lugar> travar(UUID id) {
        return jdbc.query("SELECT * FROM lista_espera WHERE id = ? FOR UPDATE", (l, n) -> lugar(l), id).stream().findFirst();
    }

    /** Offers the place to the first one waiting, if there is one. */
    public Optional<UUID> ofertarAoPrimeiro(UUID provaId, Instant ofertaAte) {
        return jdbc.queryForList("""
                UPDATE lista_espera SET status = 'OFERTADA', oferta_ate = ?
                 WHERE (prova_id, posicao) = (
                     SELECT prova_id, posicao FROM lista_espera WHERE prova_id = ? AND status = 'EM_ESPERA'
                      ORDER BY posicao LIMIT 1 FOR UPDATE SKIP LOCKED)
                RETURNING id""", UUID.class, Timestamp.from(ofertaAte), provaId).stream().findFirst();
    }

    public void mudarStatus(UUID id, StatusEspera status) {
        jdbc.update("UPDATE lista_espera SET status = ? WHERE id = ?", status.name(), id);
    }

    public record OfertaVencida(UUID id, UUID provaId) {
    }

    public List<OfertaVencida> travarOfertasVencidas(Instant agora, int limite) {
        return jdbc.query("""
                SELECT id, prova_id FROM lista_espera WHERE status = 'OFERTADA' AND oferta_ate < ?
                 LIMIT ? FOR UPDATE SKIP LOCKED""", (l, n) -> new OfertaVencida(l.getObject("id", UUID.class),
                l.getObject("prova_id", UUID.class)), Timestamp.from(agora), limite);
    }

    private static Lugar lugar(ResultSet l) throws SQLException {
        Timestamp oferta = l.getTimestamp("oferta_ate");
        return new Lugar(l.getObject("id", UUID.class), l.getObject("prova_id", UUID.class), l.getString("cpf_hash"),
                l.getString("nome_cifrado"), l.getBoolean("nome_publico"), l.getString("categoria"),
                Meio.valueOf(l.getString("meio")), oferta == null ? null : oferta.toInstant(),
                StatusEspera.valueOf(l.getString("status")));
    }
}
