package br.pucminas.chave.vistorias.infraestrutura.persistencia;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.vistorias.dominio.Ambiente;
import br.pucminas.chave.vistorias.dominio.ItemVistoriado;
import br.pucminas.chave.vistorias.dominio.Reparo;
import br.pucminas.chave.vistorias.dominio.ReparoId;
import br.pucminas.chave.vistorias.dominio.StatusReparo;
import br.pucminas.chave.vistorias.dominio.StatusVistoria;
import br.pucminas.chave.vistorias.dominio.TipoVistoria;
import br.pucminas.chave.vistorias.dominio.Vistoria;
import br.pucminas.chave.vistorias.dominio.VistoriaId;
import br.pucminas.chave.vistorias.dominio.Vistorias;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The rooms are written once, when the inspection is concluded; the repairs are upserted. */
@Repository
class VistoriasJdbc implements Vistorias {

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    VistoriasJdbc(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<Vistoria> porId(VistoriaId id) {
        return jdbc.sql("SELECT * FROM vistorias.vistoria WHERE id = ?").param(id.valor())
                .query(this::mapear).optional();
    }

    @Override
    public Optional<Vistoria> doContrato(ContratoId contratoId, TipoVistoria tipo) {
        return jdbc.sql("SELECT * FROM vistorias.vistoria WHERE contrato_id = ? AND tipo = ?")
                .params(contratoId.valor(), tipo.name()).query(this::mapear).optional();
    }

    @Override
    public List<Vistoria> doContrato(ContratoId contratoId) {
        return jdbc.sql("SELECT * FROM vistorias.vistoria WHERE contrato_id = ? ORDER BY agendada_para")
                .param(contratoId.valor()).query(this::mapear).list();
    }

    @Override
    public void salvar(Vistoria v) {
        Timestamp concluidaEm = v.concluidaEm() == null ? null : Timestamp.from(v.concluidaEm());
        if (v.versao() == 0) {
            jdbc.sql("""
                            INSERT INTO vistorias.vistoria (id, contrato_id, tipo, inquilino_id, agendada_para, status,
                                   vistoriador, concluida_em, versao)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1)""")
                    .params(v.id().valor(), v.contratoId().valor(), v.tipo().name(), v.inquilino().valor(),
                            v.agendadaPara(), v.status().name(), v.vistoriador(), concluidaEm)
                    .update();
        } else {
            int linhas = jdbc.sql("""
                            UPDATE vistorias.vistoria SET status = ?, vistoriador = ?, concluida_em = ?,
                                   versao = versao + 1
                             WHERE id = ? AND versao = ?""")
                    .params(v.status().name(), v.vistoriador(), concluidaEm, v.id().valor(), v.versao())
                    .update();
            if (linhas == 0) throw new OptimisticLockingFailureException("Vistoria " + v.id() + " mudou");
        }
        v.ambientes().forEach(ambiente -> jdbc.sql("""
                        INSERT INTO vistorias.ambiente (id, vistoria_id, nome, itens) VALUES (?, ?, ?, ?::jsonb)
                        ON CONFLICT (vistoria_id, nome) DO NOTHING""")
                .params(UUID.randomUUID(), v.id().valor(), ambiente.nome(), escrever(ambiente.itens()))
                .update());
        v.reparos().forEach(reparo -> jdbc.sql("""
                        INSERT INTO vistorias.reparo (id, vistoria_id, ambiente, item, descricao, orcamento,
                               apontado_em, status)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (id) DO UPDATE SET status = EXCLUDED.status""")
                .params(reparo.id().valor(), v.id().valor(), reparo.ambiente(), reparo.item(), reparo.descricao(),
                        reparo.orcamento().valor(), Timestamp.from(reparo.apontadoEm()), reparo.status().name())
                .update());
    }

    private Vistoria mapear(ResultSet rs, int linha) throws SQLException {
        VistoriaId id = new VistoriaId(rs.getObject("id", UUID.class));
        Timestamp concluidaEm = rs.getTimestamp("concluida_em");
        return Vistoria.reconstituir(id,
                new ContratoId(rs.getObject("contrato_id", UUID.class)),
                TipoVistoria.valueOf(rs.getString("tipo")),
                new PessoaId(rs.getObject("inquilino_id", UUID.class)),
                rs.getDate("agendada_para").toLocalDate(),
                ambientes(id),
                reparos(id),
                StatusVistoria.valueOf(rs.getString("status")),
                rs.getString("vistoriador"),
                concluidaEm == null ? null : concluidaEm.toInstant(),
                rs.getLong("versao"));
    }

    private List<Ambiente> ambientes(VistoriaId id) {
        return jdbc.sql("SELECT nome, itens::text AS itens FROM vistorias.ambiente WHERE vistoria_id = ? ORDER BY nome")
                .param(id.valor())
                .query((rs, linha) -> new Ambiente(rs.getString("nome"), ler(rs.getString("itens"))))
                .list();
    }

    private List<Reparo> reparos(VistoriaId id) {
        return jdbc.sql("SELECT * FROM vistorias.reparo WHERE vistoria_id = ? ORDER BY apontado_em")
                .param(id.valor())
                .query((rs, linha) -> Reparo.reconstituir(
                        new ReparoId(rs.getObject("id", UUID.class)),
                        rs.getString("ambiente"),
                        rs.getString("item"),
                        rs.getString("descricao"),
                        Dinheiro.de(rs.getBigDecimal("orcamento")),
                        rs.getTimestamp("apontado_em").toInstant(),
                        StatusReparo.valueOf(rs.getString("status"))))
                .list();
    }

    private String escrever(List<ItemVistoriado> itens) {
        try {
            return json.writeValueAsString(itens);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<ItemVistoriado> ler(String texto) {
        try {
            return json.readValue(texto, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
