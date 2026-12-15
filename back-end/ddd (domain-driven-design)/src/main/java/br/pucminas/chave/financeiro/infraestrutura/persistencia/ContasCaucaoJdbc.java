package br.pucminas.chave.financeiro.infraestrutura.persistencia;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.financeiro.dominio.AcertoCaucao;
import br.pucminas.chave.financeiro.dominio.ContaCaucao;
import br.pucminas.chave.financeiro.dominio.ContasCaucao;
import br.pucminas.chave.financeiro.dominio.Debito;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** The settlement is kept with its list of debts, so anyone can check the computation later. */
@Repository
class ContasCaucaoJdbc implements ContasCaucao {

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    ContasCaucaoJdbc(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<ContaCaucao> porId(ContratoId contratoId) {
        return jdbc.sql("SELECT * FROM financeiro.conta_caucao WHERE contrato_id = ?").param(contratoId.valor())
                .query((rs, linha) -> mapear(contratoId, rs)).optional();
    }

    @Override
    public void salvar(ContaCaucao conta) {
        if (conta.versao() == 0) {
            jdbc.sql("""
                            INSERT INTO financeiro.conta_caucao (contrato_id, depositado, rendimentos, versao)
                            VALUES (?, ?, ?, 1)""")
                    .params(conta.contratoId().valor(), conta.depositado().valor(), conta.rendimentos().valor())
                    .update();
            return;
        }
        AcertoCaucao acerto = conta.acerto().orElse(null);
        int linhas = jdbc.sql("""
                        UPDATE financeiro.conta_caucao SET acertada_em = ?, debitos = ?, total_debitos = ?,
                               devolvido = ?, cobrado = ?, versao = versao + 1
                         WHERE contrato_id = ? AND versao = ?""")
                .params(acerto == null ? null : acerto.data(),
                        acerto == null ? null : escrever(acerto.debitos()),
                        acerto == null ? null : acerto.totalDebitos().valor(),
                        acerto == null ? null : acerto.aDevolver().valor(),
                        acerto == null ? null : acerto.aCobrar().valor(),
                        conta.contratoId().valor(), conta.versao())
                .update();
        if (linhas == 0) {
            throw new OptimisticLockingFailureException("Conta da caução " + conta.contratoId() + " mudou");
        }
    }

    private ContaCaucao mapear(ContratoId contratoId, ResultSet rs) throws SQLException {
        Dinheiro depositado = Dinheiro.de(rs.getBigDecimal("depositado"));
        Dinheiro rendimentos = Dinheiro.de(rs.getBigDecimal("rendimentos"));
        Date acertadaEm = rs.getDate("acertada_em");
        AcertoCaucao acerto = acertadaEm == null ? null
                : new AcertoCaucao(depositado, rendimentos, ler(rs.getString("debitos")), acertadaEm.toLocalDate());
        return ContaCaucao.reconstituir(contratoId, depositado, rendimentos, acerto, rs.getLong("versao"));
    }

    private String escrever(List<Debito> debitos) {
        try {
            return json.writeValueAsString(debitos);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Debito> ler(String texto) {
        try {
            return json.readValue(texto, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
