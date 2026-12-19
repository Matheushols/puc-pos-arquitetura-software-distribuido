package br.pucminas.martelo.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.martelo.aplicacao.portas.Leiloes;
import br.pucminas.martelo.dominio.Leilao;
import br.pucminas.martelo.dominio.StatusLeilao;

@Repository
class LeilaoRepository implements Leiloes {

    private static final String SELECT =
            "SELECT id, codigo, nome, inicio, comissao_percentual, status FROM leilao ";

    private final JdbcClient jdbc;

    LeilaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void incluir(Leilao leilao) {
        jdbc.sql("""
                INSERT INTO leilao (id, codigo, nome, inicio, comissao_percentual, status)
                VALUES (:id, :codigo, :nome, :inicio, :comissao, :status)
                """)
                .param("id", leilao.id()).param("codigo", leilao.codigo()).param("nome", leilao.nome())
                .param("inicio", Colunas.noBanco(leilao.inicio())).param("comissao", leilao.comissaoPercentual())
                .param("status", leilao.status().name()).update();
    }

    @Override
    public void atualizar(Leilao leilao) {
        jdbc.sql("UPDATE leilao SET status = :status WHERE id = :id")
                .param("status", leilao.status().name()).param("id", leilao.id()).update();
    }

    @Override
    public Optional<Leilao> porCodigo(String codigo) {
        return jdbc.sql(SELECT + "WHERE codigo = :codigo").param("codigo", codigo)
                .query((linha, numero) -> ler(linha)).optional();
    }

    @Override
    public Optional<Leilao> travar(String codigo) {
        return jdbc.sql(SELECT + "WHERE codigo = :codigo FOR NO KEY UPDATE").param("codigo", codigo)
                .query((linha, numero) -> ler(linha)).optional();
    }

    @Override
    public List<Leilao> todos() {
        return jdbc.sql(SELECT + "ORDER BY inicio DESC, codigo LIMIT 200")
                .query((linha, numero) -> ler(linha)).list();
    }

    @Override
    public int anonimizarAntesDe(Instant limite) {
        jdbc.sql("""
                UPDATE evento_lote e
                SET dados = e.dados - 'comprador' - 'vencedor', destinatario = NULL, dados_reservados = NULL
                FROM lote l JOIN leilao le ON le.id = l.leilao_id
                WHERE l.id = e.lote_id AND le.inicio < :limite
                  AND (e.destinatario IS NOT NULL OR e.dados <> e.dados - 'comprador' - 'vencedor')
                """)
                .param("limite", Colunas.noBanco(limite)).update();
        return jdbc.sql("""
                UPDATE comprador c
                SET usuario_keycloak = NULL, nome = 'Anonimizado', documento_cifrado = NULL, cidade_uf = '-'
                WHERE c.nome <> 'Anonimizado'
                  AND EXISTS (SELECT 1 FROM habilitacao h WHERE h.comprador_id = c.id)
                  AND NOT EXISTS (SELECT 1 FROM habilitacao h JOIN leilao le ON le.id = h.leilao_id
                                  WHERE h.comprador_id = c.id AND le.inicio >= :limite)
                """).param("limite", Colunas.noBanco(limite)).update();
    }

    static Leilao ler(ResultSet linha) throws SQLException {
        return new Leilao(Colunas.uuid(linha, "id"), linha.getString("codigo"), linha.getString("nome"),
                Colunas.instante(linha, "inicio"), linha.getBigDecimal("comissao_percentual"),
                StatusLeilao.valueOf(linha.getString("status")));
    }
}
