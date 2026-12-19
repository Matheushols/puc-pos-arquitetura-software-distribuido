package br.pucminas.martelo.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.CadastroLote;
import br.pucminas.martelo.dominio.Comprador;
import br.pucminas.martelo.dominio.EstadoPregao;
import br.pucminas.martelo.dominio.Leilao;
import br.pucminas.martelo.dominio.Lote;
import br.pucminas.martelo.dominio.Participante;
import br.pucminas.martelo.dominio.StatusLeilao;
import br.pucminas.martelo.dominio.StatusLote;

@Repository
class LoteRepository implements Lotes {

    private static final String SELECT = """
            SELECT l.id, l.numero, l.descricao, l.quantidade_cabecas, l.lance_inicial, l.incremento, l.duracao_ms,
                   l.valor_atual, l.comprador_lider, l.sequencia, l.fim_previsto, l.restante_pausado_ms, l.status,
                   le.id AS leilao_id, le.codigo, le.nome AS leilao_nome, le.inicio, le.comissao_percentual,
                   le.status AS leilao_status,
                   c.usuario_keycloak, c.nome AS comprador_nome, c.cidade_uf
            FROM lote l
            JOIN leilao le ON le.id = l.leilao_id
            LEFT JOIN comprador c ON c.id = l.comprador_lider
            """;

    private final JdbcClient jdbc;

    LoteRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean incluir(Lote lote) {
        CadastroLote cadastro = lote.cadastro();
        return jdbc.sql("""
                INSERT INTO lote (id, leilao_id, numero, descricao, quantidade_cabecas, lance_inicial, incremento,
                                  duracao_ms, status)
                VALUES (:id, :leilao, :numero, :descricao, :cabecas, :inicial, :incremento, :duracao, :status)
                ON CONFLICT (leilao_id, numero) DO NOTHING
                """)
                .param("id", lote.id()).param("leilao", lote.leilao().id()).param("numero", cadastro.numero())
                .param("descricao", cadastro.descricao()).param("cabecas", cadastro.quantidadeCabecas())
                .param("inicial", cadastro.lanceInicial()).param("incremento", cadastro.incremento())
                .param("duracao", cadastro.duracao().toMillis()).param("status", lote.estado().status().name())
                .update() == 1;
    }

    @Override
    public void atualizar(Lote lote) {
        EstadoPregao estado = lote.estado();
        jdbc.sql("""
                UPDATE lote
                SET status = :status, sequencia = :sequencia, valor_atual = :valor, comprador_lider = :lider,
                    fim_previsto = :fim, restante_pausado_ms = :restante, versao = versao + 1
                WHERE id = :id
                """)
                .param("status", estado.status().name()).param("sequencia", estado.sequencia())
                .param("valor", estado.valorAtual())
                .param("lider", estado.lider() == null ? null : estado.lider().compradorId())
                .param("fim", Colunas.noBanco(estado.fimPrevisto()))
                .param("restante", estado.restante() == null ? null : estado.restante().toMillis())
                .param("id", lote.id()).update();
    }

    /** Two statements: after waiting for the lock, the join has to be read again to bring the new leader. */
    @Override
    public Optional<Lote> travar(String leilao, int numero) {
        return jdbc.sql("""
                SELECT l.id FROM lote l JOIN leilao le ON le.id = l.leilao_id
                WHERE le.codigo = :leilao AND l.numero = :numero
                FOR UPDATE OF l
                """).param("leilao", leilao).param("numero", numero)
                .query(UUID.class).optional().map(this::porId);
    }

    @Override
    public Optional<Lote> travarVencido(Instant agora) {
        return jdbc.sql("""
                SELECT id FROM lote
                WHERE status = 'ABERTO' AND fim_previsto <= :agora
                ORDER BY fim_previsto LIMIT 1
                FOR UPDATE SKIP LOCKED
                """).param("agora", Colunas.noBanco(agora))
                .query(UUID.class).optional().map(this::porId);
    }

    private Lote porId(UUID id) {
        return jdbc.sql(SELECT + "WHERE l.id = :id").param("id", id).query(LoteRepository::ler).single();
    }

    @Override
    public List<Lote> doLeilao(UUID leilaoId) {
        return jdbc.sql(SELECT + "WHERE l.leilao_id = :leilao ORDER BY l.numero").param("leilao", leilaoId)
                .query(LoteRepository::ler).list();
    }

    @Override
    public boolean algumEmPregao(UUID leilaoId) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM lote WHERE leilao_id = :leilao AND status IN ('ABERTO', 'PAUSADO'))
                """).param("leilao", leilaoId).query(Boolean.class).single();
    }

    @Override
    public Map<String, Map<Integer, Long>> sequencias(Collection<String> leiloes) {
        Map<String, Map<Integer, Long>> porLeilao = new HashMap<>();
        if (!leiloes.isEmpty()) {
            jdbc.sql("""
                    SELECT le.codigo, l.numero, l.sequencia FROM lote l JOIN leilao le ON le.id = l.leilao_id
                    WHERE le.codigo IN (:leiloes)
                    """).param("leiloes", leiloes).query(linha -> {
                        porLeilao.computeIfAbsent(linha.getString("codigo"), codigo -> new HashMap<>())
                                .put(linha.getInt("numero"), linha.getLong("sequencia"));
                    });
        }
        return porLeilao;
    }

    private static Lote ler(ResultSet linha, int numero) throws SQLException {
        Leilao leilao = new Leilao(Colunas.uuid(linha, "leilao_id"), linha.getString("codigo"),
                linha.getString("leilao_nome"), Colunas.instante(linha, "inicio"),
                linha.getBigDecimal("comissao_percentual"), StatusLeilao.valueOf(linha.getString("leilao_status")));
        CadastroLote cadastro = new CadastroLote(linha.getInt("numero"), linha.getString("descricao"),
                linha.getInt("quantidade_cabecas"), linha.getBigDecimal("lance_inicial"),
                linha.getBigDecimal("incremento"), Duration.ofMillis(linha.getLong("duracao_ms")));
        return new Lote(Colunas.uuid(linha, "id"), leilao, cadastro, lerEstado(linha));
    }

    private static EstadoPregao lerEstado(ResultSet linha) throws SQLException {
        Long restante = linha.getObject("restante_pausado_ms", Long.class);
        return new EstadoPregao(StatusLote.valueOf(linha.getString("status")), linha.getLong("sequencia"),
                linha.getBigDecimal("valor_atual"), lerLider(linha), Colunas.instante(linha, "fim_previsto"),
                restante == null ? null : Duration.ofMillis(restante));
    }

    private static Participante lerLider(ResultSet linha) throws SQLException {
        UUID lider = Colunas.uuid(linha, "comprador_lider");
        return lider == null ? null : new Participante(lider, Colunas.uuid(linha, "usuario_keycloak"),
                Comprador.apelido(linha.getString("comprador_nome"), linha.getString("cidade_uf")));
    }
}
