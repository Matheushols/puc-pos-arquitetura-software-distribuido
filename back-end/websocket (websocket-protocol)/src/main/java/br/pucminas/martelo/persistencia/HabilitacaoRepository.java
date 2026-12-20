package br.pucminas.martelo.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.martelo.aplicacao.HabilitacaoDoComprador;
import br.pucminas.martelo.aplicacao.portas.Habilitacoes;
import br.pucminas.martelo.dominio.Habilitacao;
import br.pucminas.martelo.dominio.StatusHabilitacao;

@Repository
class HabilitacaoRepository implements Habilitacoes {

    private static final String SELECT = """
            SELECT comprador_id, leilao_id, limite_credito, comprometido, status FROM habilitacao
            WHERE comprador_id = :comprador AND leilao_id = :leilao
            """;

    private final JdbcClient jdbc;

    HabilitacaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void incluir(Habilitacao habilitacao) {
        jdbc.sql("""
                INSERT INTO habilitacao (comprador_id, leilao_id, limite_credito, comprometido, status)
                VALUES (:comprador, :leilao, :limite, :comprometido, :status)
                ON CONFLICT (comprador_id, leilao_id) DO NOTHING
                """)
                .param("comprador", habilitacao.compradorId()).param("leilao", habilitacao.leilaoId())
                .param("limite", habilitacao.limiteCredito()).param("comprometido", habilitacao.comprometido())
                .param("status", habilitacao.status().name()).update();
    }

    @Override
    public void decidir(Habilitacao habilitacao, String decididaPor) {
        jdbc.sql("""
                UPDATE habilitacao SET status = :status, limite_credito = :limite, aprovada_por = :quem
                WHERE comprador_id = :comprador AND leilao_id = :leilao
                """)
                .param("status", habilitacao.status().name()).param("limite", habilitacao.limiteCredito())
                .param("quem", decididaPor).param("comprador", habilitacao.compradorId())
                .param("leilao", habilitacao.leilaoId()).update();
    }

    @Override
    public void devolverParaAnalise(UUID compradorId) {
        jdbc.sql("""
                UPDATE habilitacao SET status = 'SOLICITADA', aprovada_por = NULL
                WHERE comprador_id = :comprador AND status = 'APROVADA'
                """).param("comprador", compradorId).update();
    }

    @Override
    public void comprometer(Habilitacao habilitacao) {
        jdbc.sql("""
                UPDATE habilitacao SET comprometido = :comprometido
                WHERE comprador_id = :comprador AND leilao_id = :leilao
                """)
                .param("comprometido", habilitacao.comprometido()).param("comprador", habilitacao.compradorId())
                .param("leilao", habilitacao.leilaoId()).update();
    }

    @Override
    public Optional<Habilitacao> buscar(UUID compradorId, UUID leilaoId) {
        return ler(SELECT, compradorId, leilaoId);
    }

    @Override
    public Optional<Habilitacao> travar(UUID compradorId, UUID leilaoId) {
        return ler(SELECT + "FOR UPDATE", compradorId, leilaoId);
    }

    private Optional<Habilitacao> ler(String sql, UUID compradorId, UUID leilaoId) {
        return jdbc.sql(sql).param("comprador", compradorId).param("leilao", leilaoId)
                .query((linha, numero) -> ler(linha)).optional();
    }

    @Override
    public List<HabilitacaoDoComprador> doLeilao(UUID leilaoId) {
        return jdbc.sql("""
                SELECT h.comprador_id, h.leilao_id, h.limite_credito, h.comprometido, h.status, c.nome, c.cidade_uf
                FROM habilitacao h JOIN comprador c ON c.id = h.comprador_id
                WHERE h.leilao_id = :leilao ORDER BY c.nome, c.id
                """).param("leilao", leilaoId)
                .query((linha, numero) -> new HabilitacaoDoComprador(linha.getString("nome"),
                        linha.getString("cidade_uf"), ler(linha))).list();
    }

    private static Habilitacao ler(ResultSet linha) throws SQLException {
        return new Habilitacao(Colunas.uuid(linha, "comprador_id"), Colunas.uuid(linha, "leilao_id"),
                linha.getBigDecimal("limite_credito"), linha.getBigDecimal("comprometido"),
                StatusHabilitacao.valueOf(linha.getString("status")));
    }
}
