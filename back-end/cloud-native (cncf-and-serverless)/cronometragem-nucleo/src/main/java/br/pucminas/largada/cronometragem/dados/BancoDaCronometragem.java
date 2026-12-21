package br.pucminas.largada.cronometragem.dados;

import br.pucminas.largada.cronometragem.regras.CalculoDeTempos;
import br.pucminas.largada.cronometragem.regras.Ponto;
import br.pucminas.largada.cronometragem.regras.Tempos;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The tables of the timing context, shared by the processor and Resultados. */
@Repository
public class BancoDaCronometragem {

    private static final RowMapper<Participante> PARTICIPANTE = (l, n) -> new Participante(
            l.getObject("inscricao_id", UUID.class), l.getObject("prova_id", UUID.class), l.getInt("numero_peito"),
            l.getString("chip"), l.getString("categoria"), l.getString("nome_cifrado"), l.getBoolean("nome_publico"));

    private final JdbcTemplate jdbc;

    BancoDaCronometragem(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void guardarProva(UUID id, String nome, String cidade, Instant largada, List<Ponto> pontos) {
        int nova = jdbc.update("""
                INSERT INTO prova (id, nome, cidade, largada) VALUES (?, ?, ?, ?) ON CONFLICT (id) DO NOTHING""",
                id, nome, cidade, ts(largada));
        if (nova == 1) {
            pontos.forEach(p -> jdbc.update("INSERT INTO ponto_controle (prova_id, codigo, ordem, distancia_m) VALUES (?, ?, ?, ?)",
                    id, p.codigo(), p.ordem(), p.distanciaM()));
        }
    }

    /** The checkpoints are read after the row, never inside its mapper: a nested query would take a second connection. */
    public Optional<ProvaCronometrada> prova(UUID id) {
        return jdbc.query("SELECT * FROM prova WHERE id = ?", (l, n) -> new ProvaCronometrada(id, l.getString("nome"),
                        l.getString("cidade"), instante(l, "largada"), instante(l, "tiro"), instante(l, "oficializada_em"),
                        List.of()), id)
                .stream().findFirst()
                .map(p -> new ProvaCronometrada(id, p.nome(), p.cidade(), p.largada(), p.tiro(), p.oficializadaEm(), pontos(id)));
    }

    /** The row of the race is the lock of the operations that touch all its results. */
    public Optional<ProvaCronometrada> travarProva(UUID id) {
        jdbc.queryForList("SELECT id FROM prova WHERE id = ? FOR UPDATE", UUID.class, id);
        return prova(id);
    }

    private List<Ponto> pontos(UUID provaId) {
        return jdbc.query("SELECT * FROM ponto_controle WHERE prova_id = ? ORDER BY ordem", (l, n) ->
                new Ponto(l.getString("codigo"), l.getInt("ordem"), l.getInt("distancia_m")), provaId);
    }

    public void registrarTiro(UUID provaId, Instant tiro) {
        jdbc.update("UPDATE prova SET tiro = ? WHERE id = ?", ts(tiro), provaId);
    }

    public void oficializar(UUID provaId, Instant agora) {
        jdbc.update("UPDATE prova SET oficializada_em = ? WHERE id = ?", ts(agora), provaId);
    }

    public void guardarParticipante(Participante p) {
        jdbc.update("""
                INSERT INTO participante (inscricao_id, prova_id, numero_peito, chip, categoria, nome_cifrado, nome_publico)
                VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (inscricao_id) DO NOTHING""", p.inscricaoId(), p.provaId(),
                p.numeroPeito(), p.chip(), p.categoria(), p.nomeCifrado(), p.nomePublico());
    }

    public void removerParticipante(UUID inscricaoId) {
        jdbc.update("DELETE FROM participante WHERE inscricao_id = ?", inscricaoId);
    }

    public Optional<Participante> participantePorPeito(UUID provaId, int numero) {
        return jdbc.query("SELECT * FROM participante WHERE prova_id = ? AND numero_peito = ?", PARTICIPANTE, provaId, numero)
                .stream().findFirst();
    }

    public Optional<Participante> participante(UUID inscricaoId) {
        return jdbc.query("SELECT * FROM participante WHERE inscricao_id = ?", PARTICIPANTE, inscricaoId).stream().findFirst();
    }

    /** In the order of the ids, so two replicas locking runners of the same batch never deadlock. */
    public Map<String, Participante> travarPorChip(UUID provaId, Collection<String> chips) {
        Map<String, Participante> porChip = new HashMap<>();
        jdbc.query("SELECT * FROM participante WHERE prova_id = ? AND chip = ANY (?) ORDER BY inscricao_id FOR UPDATE",
                PARTICIPANTE, provaId, chips.toArray(String[]::new)).forEach(p -> porChip.put(p.chip(), p));
        return porChip;
    }

    public record NovaPassagem(UUID inscricaoId, String ponto, Instant instante, String tapeteId) {
    }

    /** RN07: the earliest instant of a mat stays, in whatever order the readings arrive. */
    public void registrarPassagens(List<NovaPassagem> passagens) {
        jdbc.batchUpdate("""
                INSERT INTO passagem (inscricao_id, ponto, instante, tapete_id) VALUES (?, ?, ?, ?)
                ON CONFLICT (inscricao_id, ponto) DO UPDATE SET instante = EXCLUDED.instante, tapete_id = EXCLUDED.tapete_id
                 WHERE EXCLUDED.instante < passagem.instante""", passagens, 500, (comando, p) -> {
            comando.setObject(1, p.inscricaoId());
            comando.setString(2, p.ponto());
            comando.setTimestamp(3, ts(p.instante()));
            comando.setString(4, p.tapeteId());
        });
    }

    /** A gun given later than the scheduled start: what came before it was warm-up, not race. */
    public void apagarPassagensAntesDe(UUID provaId, Instant instante) {
        jdbc.update("""
                DELETE FROM passagem p USING participante pa
                 WHERE p.inscricao_id = pa.inscricao_id AND pa.prova_id = ? AND p.instante < ?""", provaId, ts(instante));
    }

    public void registrarOrfa(UUID provaId, String chip, String ponto, Instant instante, String tapeteId) {
        jdbc.update("INSERT INTO leitura_orfa (prova_id, chip, ponto, instante, tapete_id) VALUES (?, ?, ?, ?, ?)",
                provaId, chip, ponto, ts(instante), tapeteId);
    }

    /** Recomputes the times of these runners from all their passages. */
    public void recalcular(ProvaCronometrada prova, Collection<UUID> inscricoes) {
        if (inscricoes.isEmpty()) {
            return;
        }
        Map<UUID, Map<String, Instant>> passagens = new HashMap<>();
        jdbc.query("SELECT inscricao_id, ponto, instante FROM passagem WHERE inscricao_id = ANY (?)", linha -> {
            passagens.computeIfAbsent(linha.getObject("inscricao_id", UUID.class), id -> new HashMap<>())
                    .put(linha.getString("ponto"), instante(linha, "instante"));
        }, (Object) inscricoes.toArray(UUID[]::new));
        Map<UUID, String> decisoes = new HashMap<>();
        jdbc.query("SELECT inscricao_id, decisao FROM resultado WHERE inscricao_id = ANY (?) AND decisao IS NOT NULL",
                linha -> { decisoes.put(linha.getObject("inscricao_id", UUID.class), linha.getString("decisao")); },
                (Object) inscricoes.toArray(UUID[]::new));
        List<Object[]> linhas = new ArrayList<>();
        for (UUID id : inscricoes) {
            if ("DESCLASSIFICADO".equals(decisoes.get(id))) {
                continue;
            }
            Tempos tempos = CalculoDeTempos.calcular(prova.inicio(), prova.pontos(),
                    passagens.getOrDefault(id, Map.of()), "ACEITO".equals(decisoes.get(id)));
            linhas.add(new Object[]{id, prova.id(), ms(tempos.bruto()), ms(tempos.liquido()), tempos.status().name(), tempos.motivo()});
        }
        jdbc.batchUpdate("""
                INSERT INTO resultado (inscricao_id, prova_id, tempo_bruto_ms, tempo_liquido_ms, status, motivo)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (inscricao_id) DO UPDATE SET tempo_bruto_ms = EXCLUDED.tempo_bruto_ms,
                    tempo_liquido_ms = EXCLUDED.tempo_liquido_ms, status = EXCLUDED.status, motivo = EXCLUDED.motivo,
                    atualizado_em = now()""", linhas);
    }

    public List<UUID> inscricoesDaProva(UUID provaId) {
        return jdbc.queryForList("SELECT inscricao_id FROM participante WHERE prova_id = ?", UUID.class, provaId);
    }

    private static Integer ms(Duration duracao) {
        return duracao == null ? null : Math.toIntExact(duracao.toMillis());
    }

    private static Timestamp ts(Instant instante) {
        return instante == null ? null : Timestamp.from(instante);
    }

    private static Instant instante(ResultSet linha, String coluna) throws SQLException {
        Timestamp valor = linha.getTimestamp(coluna);
        return valor == null ? null : valor.toInstant();
    }
}
