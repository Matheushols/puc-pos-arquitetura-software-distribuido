package br.pucminas.chave.locacao.infraestrutura.persistencia;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.proposta.Lado;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import br.pucminas.chave.locacao.dominio.proposta.Propostas;
import br.pucminas.chave.locacao.dominio.proposta.RodadaNegociacao;
import br.pucminas.chave.locacao.dominio.proposta.StatusProposta;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The proposal and its rounds are loaded and saved together, as one aggregate. */
@Repository
class PropostasJdbc implements Propostas {

    private final JdbcClient jdbc;

    PropostasJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Proposta> porId(PropostaId id) {
        return jdbc.sql("""
                        SELECT id, anuncio_id, interessado_id, proprietario_id, entrada_desejada, status, versao
                          FROM locacao.proposta WHERE id = ?""")
                .param(id.valor())
                .query((rs, linha) -> Proposta.reconstituir(id,
                        new AnuncioId(rs.getObject("anuncio_id", UUID.class)),
                        new PessoaId(rs.getObject("interessado_id", UUID.class)),
                        new PessoaId(rs.getObject("proprietario_id", UUID.class)),
                        rs.getDate("entrada_desejada").toLocalDate(),
                        StatusProposta.valueOf(rs.getString("status")),
                        rodadas(id),
                        rs.getLong("versao")))
                .optional();
    }

    private List<RodadaNegociacao> rodadas(PropostaId id) {
        return jdbc.sql("""
                        SELECT numero, autor, valor, em, valida_ate FROM locacao.rodada_negociacao
                         WHERE proposta_id = ? ORDER BY numero""")
                .param(id.valor())
                .query((rs, linha) -> new RodadaNegociacao(rs.getInt("numero"), Lado.valueOf(rs.getString("autor")),
                        Dinheiro.de(rs.getBigDecimal("valor")), rs.getTimestamp("em").toInstant(),
                        rs.getTimestamp("valida_ate").toInstant()))
                .list();
    }

    @Override
    public List<PropostaId> emNegociacaoDoAnuncio(AnuncioId anuncioId) {
        return jdbc.sql("SELECT id FROM locacao.proposta WHERE anuncio_id = ? AND status = 'EM_NEGOCIACAO'")
                .param(anuncioId.valor())
                .query((rs, linha) -> new PropostaId(rs.getObject("id", UUID.class))).list();
    }

    @Override
    public List<PropostaId> comRodadaVencidaAte(Instant agora) {
        return jdbc.sql("""
                        SELECT p.id FROM locacao.proposta p
                         WHERE p.status = 'EM_NEGOCIACAO'
                           AND (SELECT max(r.valida_ate) FROM locacao.rodada_negociacao r
                                WHERE r.proposta_id = p.id) < ?""")
                .param(Timestamp.from(agora))
                .query((rs, linha) -> new PropostaId(rs.getObject("id", UUID.class))).list();
    }

    @Override
    public void salvar(Proposta proposta) {
        if (proposta.versao() == 0) {
            jdbc.sql("""
                            INSERT INTO locacao.proposta (id, anuncio_id, interessado_id, proprietario_id,
                                                          entrada_desejada, status, versao)
                            VALUES (?, ?, ?, ?, ?, ?, 1)""")
                    .params(proposta.id().valor(), proposta.anuncioId().valor(), proposta.interessado().valor(),
                            proposta.proprietario().valor(), proposta.entradaDesejada(), proposta.status().name())
                    .update();
        } else {
            int linhas = jdbc.sql("""
                            UPDATE locacao.proposta SET status = ?, versao = versao + 1 WHERE id = ? AND versao = ?""")
                    .params(proposta.status().name(), proposta.id().valor(), proposta.versao())
                    .update();
            if (linhas == 0) throw new OptimisticLockingFailureException("Proposta " + proposta.id() + " mudou");
        }
        proposta.rodadas().forEach(rodada -> jdbc.sql("""
                        INSERT INTO locacao.rodada_negociacao (proposta_id, numero, autor, valor, em, valida_ate)
                        VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""")
                .params(proposta.id().valor(), rodada.numero(), rodada.autor().name(), rodada.valor().valor(),
                        Timestamp.from(rodada.em()), Timestamp.from(rodada.validaAte()))
                .update());
    }
}
