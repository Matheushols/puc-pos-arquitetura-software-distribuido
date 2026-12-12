package br.pucminas.trilha.assinaturas.persistencia;

import br.pucminas.trilha.assinaturas.dominio.Cobranca;
import br.pucminas.trilha.assinaturas.dominio.StatusCobranca;
import br.pucminas.trilha.assinaturas.dominio.TipoCobranca;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeCobrancas {

    private static final RowMapper<Cobranca> LINHA = (rs, n) -> new Cobranca(
            rs.getObject("id", UUID.class), rs.getObject("assinatura_id", UUID.class),
            rs.getObject("compra_id", UUID.class), TipoCobranca.valueOf(rs.getString("tipo")),
            rs.getBigDecimal("valor"), rs.getString("id_gateway"), StatusCobranca.valueOf(rs.getString("status")),
            rs.getTimestamp("criada_em").toInstant(),
            rs.getTimestamp("decidida_em") == null ? null : rs.getTimestamp("decidida_em").toInstant());

    private final JdbcTemplate jdbc;

    public RepositorioDeCobrancas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void salvar(Cobranca c) {
        jdbc.update("""
                        INSERT INTO cobranca (id, assinatura_id, compra_id, tipo, valor, taxa, id_gateway, status,
                                              criada_em, decidida_em)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (id) DO UPDATE SET status = EXCLUDED.status, decidida_em = EXCLUDED.decidida_em""",
                c.id(), c.assinaturaId(), c.compraId(), c.tipo().name(), c.valor(), c.taxa(), c.idGateway(),
                c.status().name(), Timestamp.from(c.criadaEm()),
                c.decididaEm() == null ? null : Timestamp.from(c.decididaEm()));
    }

    public Optional<Cobranca> porIdDoGatewayParaAlterar(String idGateway) {
        return jdbc.query("SELECT * FROM cobranca WHERE id_gateway = ? FOR UPDATE", LINHA, idGateway).stream()
                .findFirst();
    }

    public boolean pendenteDaAssinatura(UUID assinaturaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM cobranca WHERE assinatura_id = ? AND status = 'PENDENTE')",
                Boolean.class, assinaturaId));
    }

    public Optional<Cobranca> aprovadaDaCompra(UUID compraId) {
        return jdbc.query("SELECT * FROM cobranca WHERE compra_id = ? AND status = 'APROVADA'", LINHA, compraId)
                .stream().findFirst();
    }

    public Optional<Cobranca> primeiraAprovadaDaAssinatura(UUID assinaturaId) {
        return jdbc.query("""
                SELECT * FROM cobranca WHERE assinatura_id = ? AND status = 'APROVADA'
                ORDER BY decidida_em LIMIT 1""", LINHA, assinaturaId).stream().findFirst();
    }
}
