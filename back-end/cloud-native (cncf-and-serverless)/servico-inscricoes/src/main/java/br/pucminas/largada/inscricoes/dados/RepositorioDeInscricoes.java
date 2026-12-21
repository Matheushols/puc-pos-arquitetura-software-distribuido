package br.pucminas.largada.inscricoes.dados;

import br.pucminas.largada.inscricoes.dominio.Inscricao;
import br.pucminas.largada.inscricoes.dominio.Meio;
import br.pucminas.largada.inscricoes.dominio.StatusInscricao;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeInscricoes {

    private final JdbcTemplate jdbc;

    RepositorioDeInscricoes(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void inserir(Inscricao nova) {
        jdbc.update("""
                INSERT INTO inscricao (id, prova_id, cpf_hash, nome_cifrado, nome_publico, categoria, preco, meio,
                                       prazo_oferta, status, criada_em)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", nova.id(), nova.provaId(), nova.cpfHash(),
                nova.nomeCifrado(), nova.nomePublico(), nova.categoria(), nova.preco(), nova.meio().name(),
                ts(nova.prazoOferta()), nova.status().name(), ts(nova.criadaEm()));
    }

    public boolean temAtiva(UUID provaId, String cpfHash) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM inscricao WHERE prova_id = ? AND cpf_hash = ?
                                  AND status IN ('RESERVADA', 'CONFIRMADA'))""", Boolean.class, provaId, cpfHash));
    }

    public Optional<Inscricao> buscar(UUID id) {
        return jdbc.query("SELECT * FROM inscricao WHERE id = ?", (l, n) -> inscricao(l), id).stream().findFirst();
    }

    public Optional<Inscricao> travar(UUID id) {
        return jdbc.query("SELECT * FROM inscricao WHERE id = ? FOR UPDATE", (l, n) -> inscricao(l), id).stream().findFirst();
    }

    /** Starts the clock only once: a charge created again does not give more time. */
    public void iniciarPrazo(UUID id, Instant prazo, String qrCode) {
        jdbc.update("""
                UPDATE inscricao SET reservada_ate = COALESCE(reservada_ate, ?), qr_code = COALESCE(qr_code, ?)
                 WHERE id = ? AND status = 'RESERVADA'""", ts(prazo), qrCode, id);
    }

    public void confirmar(UUID id, int numeroPeito, String chip, Instant agora) {
        jdbc.update("""
                UPDATE inscricao SET status = 'CONFIRMADA', numero_peito = ?, chip = ?, confirmada_em = ?
                 WHERE id = ?""", numeroPeito, chip, ts(agora), id);
    }

    public void mudarStatus(UUID id, StatusInscricao status) {
        jdbc.update("UPDATE inscricao SET status = ?, numero_peito = NULL, chip = NULL WHERE id = ?", status.name(), id);
    }

    public record Vencida(UUID id, UUID provaId) {
    }

    /** Several replicas run this at once; each one takes different rows. */
    public List<Vencida> travarVencidas(Instant agora, int limite) {
        return jdbc.query("""
                SELECT id, prova_id FROM inscricao WHERE status = 'RESERVADA' AND reservada_ate < ?
                 ORDER BY reservada_ate LIMIT ? FOR UPDATE SKIP LOCKED""",
                (l, n) -> new Vencida(l.getObject("id", UUID.class), l.getObject("prova_id", UUID.class)), ts(agora), limite);
    }

    public List<Inscricao> semCobranca(Instant criadasAntesDe, int limite) {
        return jdbc.query("""
                SELECT * FROM inscricao WHERE status = 'RESERVADA' AND reservada_ate IS NULL AND criada_em < ?
                 ORDER BY criada_em LIMIT ?""", (l, n) -> inscricao(l), ts(criadasAntesDe), limite);
    }

    private static Inscricao inscricao(ResultSet l) throws SQLException {
        return new Inscricao(l.getObject("id", UUID.class), l.getObject("prova_id", UUID.class), l.getString("cpf_hash"),
                l.getString("nome_cifrado"), l.getBoolean("nome_publico"), l.getString("categoria"),
                (Integer) l.getObject("numero_peito"), l.getString("chip"), l.getBigDecimal("preco"),
                Meio.valueOf(l.getString("meio")), l.getString("qr_code"), instante(l, "prazo_oferta"),
                instante(l, "reservada_ate"), StatusInscricao.valueOf(l.getString("status")), instante(l, "criada_em"));
    }

    private static Timestamp ts(Instant instante) {
        return instante == null ? null : Timestamp.from(instante);
    }

    private static Instant instante(ResultSet linha, String coluna) throws SQLException {
        Timestamp valor = linha.getTimestamp(coluna);
        return valor == null ? null : valor.toInstant();
    }
}
