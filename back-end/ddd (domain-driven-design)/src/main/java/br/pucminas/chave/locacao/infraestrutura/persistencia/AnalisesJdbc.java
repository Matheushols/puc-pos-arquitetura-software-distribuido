package br.pucminas.chave.locacao.infraestrutura.persistencia;

import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.analise.AnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.Analises;
import br.pucminas.chave.locacao.dominio.analise.Renda;
import br.pucminas.chave.locacao.dominio.analise.TitularDaRenda;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import br.pucminas.chave.plataforma.cifra.Cifrador;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Section 20: the incomes (with CPFs) and their total are stored encrypted. */
@Repository
class AnalisesJdbc implements Analises {

    private record RendaGravada(String titular, String cpf, BigDecimal valor) {
    }

    private final JdbcClient jdbc;
    private final Cifrador cifrador;
    private final ObjectMapper json;

    AnalisesJdbc(JdbcClient jdbc, Cifrador cifrador, ObjectMapper json) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
        this.json = json;
    }

    @Override
    public Optional<AnaliseInquilino> daProposta(PropostaId propostaId) {
        return jdbc.sql("""
                        SELECT analista_id, aluguel, renda_total_cifrada, rendas_cifradas, decidida_em, versao
                          FROM locacao.analise_inquilino WHERE proposta_id = ?""")
                .param(propostaId.valor())
                .query((rs, linha) -> AnaliseInquilino.reconstituir(propostaId,
                        new PessoaId(rs.getObject("analista_id", UUID.class)),
                        Dinheiro.de(rs.getBigDecimal("aluguel")),
                        Dinheiro.de(cifrador.decifrar(rs.getString("renda_total_cifrada"))),
                        lerRendas(rs.getString("rendas_cifradas")),
                        rs.getTimestamp("decidida_em").toInstant(),
                        rs.getLong("versao")))
                .optional();
    }

    @Override
    public List<PropostaId> comRendasDecididasAntesDe(Instant limite) {
        return jdbc.sql("""
                        SELECT proposta_id FROM locacao.analise_inquilino
                         WHERE rendas_cifradas IS NOT NULL AND decidida_em <= ?""")
                .param(Timestamp.from(limite))
                .query((rs, linha) -> new PropostaId(rs.getObject("proposta_id", UUID.class))).list();
    }

    @Override
    public void salvar(AnaliseInquilino analise) {
        String rendas = analise.rendasApagadas() ? null : gravarRendas(analise.rendas());
        if (analise.versao() == 0) {
            jdbc.sql("""
                            INSERT INTO locacao.analise_inquilino (proposta_id, analista_id, aluguel, renda_total_cifrada,
                                                                   rendas_cifradas, decidida_em, versao)
                            VALUES (?, ?, ?, ?, ?, ?, 1)""")
                    .params(analise.propostaId().valor(), analise.analista().valor(), analise.aluguel().valor(),
                            cifrador.cifrar(analise.rendaTotal().valor().toPlainString()), rendas,
                            Timestamp.from(analise.decididaEm()))
                    .update();
        } else {
            int linhas = jdbc.sql("""
                            UPDATE locacao.analise_inquilino SET rendas_cifradas = ?, versao = versao + 1
                             WHERE proposta_id = ? AND versao = ?""")
                    .params(rendas, analise.propostaId().valor(), analise.versao())
                    .update();
            if (linhas == 0) throw new OptimisticLockingFailureException("Análise " + analise.propostaId() + " mudou");
        }
    }

    private String gravarRendas(List<Renda> rendas) {
        try {
            List<RendaGravada> gravadas = rendas.stream()
                    .map(r -> new RendaGravada(r.titular().name(), r.cpf().numero(), r.valor().valor())).toList();
            return cifrador.cifrar(json.writeValueAsString(gravadas));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Renda> lerRendas(String cifradas) {
        if (cifradas == null) return null;
        try {
            List<RendaGravada> gravadas = json.readValue(cifrador.decifrar(cifradas), new TypeReference<>() {
            });
            return gravadas.stream().map(r -> new Renda(TitularDaRenda.valueOf(r.titular()), new Cpf(r.cpf()),
                    Dinheiro.de(r.valor()))).toList();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
