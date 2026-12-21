package br.pucminas.largada.provas.dados;

import br.pucminas.largada.provas.dominio.Categoria;
import br.pucminas.largada.provas.dominio.Lote;
import br.pucminas.largada.provas.dominio.PontoControle;
import br.pucminas.largada.provas.dominio.Prova;
import br.pucminas.largada.provas.dominio.StatusProva;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeProvas {

    private final JdbcTemplate jdbc;

    RepositorioDeProvas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void inserir(Prova prova) {
        jdbc.update("""
                INSERT INTO prova (id, nome, largada, cidade, vagas, abertura_inscricoes, cancelamento_ate, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)""", prova.id(), prova.nome(), ts(prova.largada()), prova.cidade(),
                prova.vagas(), ts(prova.aberturaInscricoes()), ts(prova.cancelamentoAte()), prova.status().name());
        for (int i = 0; i < prova.lotes().size(); i++) {
            Lote lote = prova.lotes().get(i);
            jdbc.update("INSERT INTO lote (prova_id, nome, ordem, preco, ate, ate_quantidade) VALUES (?, ?, ?, ?, ?, ?)",
                    prova.id(), lote.nome(), i, lote.preco(), ts(lote.ate()), lote.ateQuantidade());
        }
        prova.pontos().forEach(p -> jdbc.update(
                "INSERT INTO ponto_controle (prova_id, codigo, ordem, distancia_m) VALUES (?, ?, ?, ?)",
                prova.id(), p.codigo(), p.ordem(), p.distanciaM()));
        prova.categorias().forEach(c -> jdbc.update(
                "INSERT INTO categoria (prova_id, nome, peito_de, peito_ate) VALUES (?, ?, ?, ?)",
                prova.id(), c.nome(), c.peitoDe(), c.peitoAte()));
    }

    public void marcarPublicada(UUID id) {
        jdbc.update("UPDATE prova SET status = 'PUBLICADA' WHERE id = ?", id);
    }

    public Optional<Prova> buscar(UUID id) {
        return jdbc.query("SELECT * FROM prova WHERE id = ?", (linha, n) -> semListas(linha), id).stream().findFirst()
                .map(this::comListas);
    }

    public List<Prova> publicadas() {
        return jdbc.query("SELECT * FROM prova WHERE status = 'PUBLICADA' ORDER BY largada", (linha, n) -> semListas(linha))
                .stream().map(this::comListas).toList();
    }

    /** The lists are read after the rows, never inside their mapper: a nested query would take a second connection. */
    private Prova semListas(ResultSet linha) throws SQLException {
        return new Prova(linha.getObject("id", UUID.class), linha.getString("nome"), instante(linha, "largada"),
                linha.getString("cidade"), linha.getInt("vagas"), instante(linha, "abertura_inscricoes"),
                instante(linha, "cancelamento_ate"), List.of(), List.of(), List.of(),
                StatusProva.valueOf(linha.getString("status")));
    }

    private Prova comListas(Prova p) {
        List<Lote> lotes = jdbc.query("SELECT * FROM lote WHERE prova_id = ? ORDER BY ordem", (l, n) -> new Lote(
                l.getString("nome"), l.getBigDecimal("preco"), instante(l, "ate"),
                (Integer) l.getObject("ate_quantidade")), p.id());
        List<PontoControle> pontos = jdbc.query("SELECT * FROM ponto_controle WHERE prova_id = ? ORDER BY ordem",
                (l, n) -> new PontoControle(l.getString("codigo"), l.getInt("ordem"), l.getInt("distancia_m")), p.id());
        List<Categoria> categorias = jdbc.query("SELECT * FROM categoria WHERE prova_id = ? ORDER BY peito_de",
                (l, n) -> new Categoria(l.getString("nome"), l.getInt("peito_de"), l.getInt("peito_ate")), p.id());
        return new Prova(p.id(), p.nome(), p.largada(), p.cidade(), p.vagas(), p.aberturaInscricoes(),
                p.cancelamentoAte(), lotes, pontos, categorias, p.status());
    }

    private static Timestamp ts(Instant instante) {
        return instante == null ? null : Timestamp.from(instante);
    }

    private static Instant instante(ResultSet linha, String coluna) throws SQLException {
        Timestamp valor = linha.getTimestamp(coluna);
        return valor == null ? null : valor.toInstant();
    }
}
