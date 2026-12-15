package br.pucminas.chave.locacao.infraestrutura.persistencia;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.comum.Periodo;
import br.pucminas.chave.locacao.dominio.contrato.Caucao;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import br.pucminas.chave.locacao.dominio.contrato.EncargosPactuados;
import br.pucminas.chave.locacao.dominio.contrato.Fianca;
import br.pucminas.chave.locacao.dominio.contrato.Garantia;
import br.pucminas.chave.locacao.dominio.contrato.IndiceReajuste;
import br.pucminas.chave.locacao.dominio.contrato.MotivoRescisao;
import br.pucminas.chave.locacao.dominio.contrato.MultaRescisoriaPactuada;
import br.pucminas.chave.locacao.dominio.contrato.Partes;
import br.pucminas.chave.locacao.dominio.contrato.PercentualAcumulado;
import br.pucminas.chave.locacao.dominio.contrato.PropostaJaTemContrato;
import br.pucminas.chave.locacao.dominio.contrato.Reajuste;
import br.pucminas.chave.locacao.dominio.contrato.Rescisao;
import br.pucminas.chave.locacao.dominio.contrato.SeguroFianca;
import br.pucminas.chave.locacao.dominio.contrato.Signatario;
import br.pucminas.chave.locacao.dominio.contrato.StatusContrato;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import br.pucminas.chave.plataforma.cifra.Cifrador;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The lease with its reviews, loaded and saved as one aggregate. The guarantee details (the guarantor's CPF and
 * income) are stored encrypted. Reviews are only ever inserted: the application user cannot change them.
 */
@Repository
class ContratosJdbc implements Contratos {

    private record DadosGarantia(BigDecimal valor, String cpf, BigDecimal renda, String apolice, BigDecimal premio) {
    }

    private final JdbcClient jdbc;
    private final Cifrador cifrador;
    private final ObjectMapper json;

    ContratosJdbc(JdbcClient jdbc, Cifrador cifrador, ObjectMapper json) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
        this.json = json;
    }

    @Override
    public Optional<Contrato> porId(ContratoId id) {
        return jdbc.sql("SELECT * FROM locacao.contrato WHERE id = ?").param(id.valor())
                .query(this::mapear).optional();
    }

    @Override
    public boolean existeParaProposta(PropostaId propostaId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM locacao.contrato WHERE proposta_id = ?)")
                .param(propostaId.valor()).query(Boolean.class).single();
    }

    @Override
    public List<ContratoId> vigentesComAniversarioAte(LocalDate data) {
        return jdbc.sql("""
                        SELECT c.id FROM locacao.contrato c
                         WHERE c.status = 'VIGENTE'
                           AND (COALESCE((SELECT max(r.data) FROM locacao.reajuste r WHERE r.contrato_id = c.id),
                                        c.inicio) + INTERVAL '1 year') <= ?""")
                .param(Date.valueOf(data)).query(this::id).list();
    }

    @Override
    public List<ContratoId> aguardandoAssinaturaCriadosAntesDe(Instant limite) {
        return jdbc.sql("SELECT id FROM locacao.contrato WHERE status = 'AGUARDANDO_ASSINATURA' AND criado_em <= ?")
                .param(Timestamp.from(limite)).query(this::id).list();
    }

    @Override
    public List<ContratoId> vigentesComFimAte(LocalDate data) {
        return jdbc.sql("SELECT id FROM locacao.contrato WHERE status = 'VIGENTE' AND fim <= ?")
                .param(Date.valueOf(data)).query(this::id).list();
    }

    @Override
    public void salvar(Contrato contrato) {
        try {
            if (contrato.versao() == 0) inserir(contrato);
            else atualizar(contrato);
        } catch (DuplicateKeyException e) {
            throw new PropostaJaTemContrato();
        }
        contrato.reajustes().forEach(reajuste -> jdbc.sql("""
                        INSERT INTO locacao.reajuste (contrato_id, data, valor_anterior, novo_valor, indice, percentual)
                        VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""")
                .params(contrato.id().valor(), reajuste.data(), reajuste.valorAnterior().valor(),
                        reajuste.novoValor().valor(), reajuste.indice().name(), reajuste.percentual().valor())
                .update());
    }

    private void inserir(Contrato c) {
        jdbc.sql("""
                        INSERT INTO locacao.contrato (id, proposta_id, anuncio_id, proprietario_id, inquilino_id,
                               inicio, fim, aluguel_inicial, dia_vencimento, indice, garantia_modalidade,
                               garantia_dados, multa_alugueis, encargo_multa_pct, encargo_juros_mes_pct,
                               assinaturas_pendentes, criado_em, status, versao)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)""")
                .params(c.id().valor(), c.propostaId().valor(), c.anuncioId().valor(),
                        c.partes().proprietario().valor(), c.partes().inquilino().valor(), c.vigencia().inicio(),
                        c.vigencia().fim(), c.aluguelInicial().valor(), c.diaVencimento(), c.indice().name(),
                        c.garantia().modalidade().name(), gravarGarantia(c.garantia()), c.multa().alugueis(),
                        c.encargos().multaPct(), c.encargos().jurosMesPct(), pendentes(c.assinaturasPendentes()),
                        Timestamp.from(c.criadoEm()), c.status().name())
                .update();
    }

    private void atualizar(Contrato c) {
        Rescisao rescisao = c.rescisao().orElse(null);
        int linhas = jdbc.sql("""
                        UPDATE locacao.contrato SET assinaturas_pendentes = ?, assinado_em = ?, rescisao_devolucao = ?,
                               rescisao_motivo = ?, rescisao_multa = ?, rescisao_solicitada_em = ?, encerrado_em = ?,
                               status = ?, versao = versao + 1
                         WHERE id = ? AND versao = ?""")
                .params(pendentes(c.assinaturasPendentes()),
                        c.assinadoEm() == null ? null : Timestamp.from(c.assinadoEm()),
                        rescisao == null ? null : rescisao.devolucao(),
                        rescisao == null ? null : rescisao.motivo().name(),
                        rescisao == null ? null : rescisao.multa().valor(),
                        rescisao == null ? null : Timestamp.from(rescisao.solicitadaEm()),
                        c.encerradoEm(), c.status().name(), c.id().valor(), c.versao())
                .update();
        if (linhas == 0) throw new OptimisticLockingFailureException("Contrato " + c.id() + " mudou");
    }

    private Contrato mapear(ResultSet rs, int linha) throws SQLException {
        ContratoId id = new ContratoId(rs.getObject("id", UUID.class));
        LocalDate devolucao = data(rs, "rescisao_devolucao");
        Rescisao rescisao = devolucao == null ? null : new Rescisao(devolucao,
                MotivoRescisao.valueOf(rs.getString("rescisao_motivo")),
                Dinheiro.de(rs.getBigDecimal("rescisao_multa")),
                rs.getTimestamp("rescisao_solicitada_em").toInstant());
        Timestamp assinadoEm = rs.getTimestamp("assinado_em");
        return Contrato.reconstituir(id,
                new PropostaId(rs.getObject("proposta_id", UUID.class)),
                new AnuncioId(rs.getObject("anuncio_id", UUID.class)),
                new Partes(new PessoaId(rs.getObject("proprietario_id", UUID.class)),
                        new PessoaId(rs.getObject("inquilino_id", UUID.class))),
                new Periodo(data(rs, "inicio"), data(rs, "fim")),
                Dinheiro.de(rs.getBigDecimal("aluguel_inicial")),
                rs.getInt("dia_vencimento"),
                IndiceReajuste.valueOf(rs.getString("indice")),
                lerGarantia(rs.getString("garantia_modalidade"), rs.getString("garantia_dados")),
                new MultaRescisoriaPactuada(rs.getInt("multa_alugueis")),
                new EncargosPactuados(rs.getBigDecimal("encargo_multa_pct"), rs.getBigDecimal("encargo_juros_mes_pct")),
                reajustes(id),
                lerPendentes(rs.getString("assinaturas_pendentes")),
                rs.getTimestamp("criado_em").toInstant(),
                assinadoEm == null ? null : assinadoEm.toInstant(),
                rescisao,
                data(rs, "encerrado_em"),
                StatusContrato.valueOf(rs.getString("status")),
                rs.getLong("versao"));
    }

    private List<Reajuste> reajustes(ContratoId id) {
        return jdbc.sql("""
                        SELECT data, valor_anterior, novo_valor, indice, percentual FROM locacao.reajuste
                         WHERE contrato_id = ? ORDER BY data""")
                .param(id.valor())
                .query((rs, linha) -> new Reajuste(data(rs, "data"), Dinheiro.de(rs.getBigDecimal("valor_anterior")),
                        Dinheiro.de(rs.getBigDecimal("novo_valor")), IndiceReajuste.valueOf(rs.getString("indice")),
                        new PercentualAcumulado(rs.getBigDecimal("percentual"))))
                .list();
    }

    private String gravarGarantia(Garantia garantia) {
        DadosGarantia dados = switch (garantia) {
            case Caucao c -> new DadosGarantia(c.valor().valor(), null, null, null, null);
            case Fianca f -> new DadosGarantia(null, f.fiador().numero(), f.rendaFiador().valor(), null, null);
            case SeguroFianca s -> new DadosGarantia(null, null, null, s.apolice(), s.premioMensal().valor());
        };
        try {
            return cifrador.cifrar(json.writeValueAsString(dados));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Garantia lerGarantia(String modalidade, String cifrados) {
        try {
            DadosGarantia d = json.readValue(cifrador.decifrar(cifrados), DadosGarantia.class);
            return switch (modalidade) {
                case "CAUCAO" -> new Caucao(Dinheiro.de(d.valor()));
                case "FIANCA" -> new Fianca(new Cpf(d.cpf()), Dinheiro.de(d.renda()));
                case "SEGURO_FIANCA" -> new SeguroFianca(d.apolice(), Dinheiro.de(d.premio()));
                default -> throw new IllegalStateException("Modalidade desconhecida: " + modalidade);
            };
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String pendentes(Set<Signatario> signatarios) {
        return signatarios.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
    }

    private static Set<Signatario> lerPendentes(String texto) {
        if (texto == null || texto.isBlank()) return EnumSet.noneOf(Signatario.class);
        return Arrays.stream(texto.split(",")).map(Signatario::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Signatario.class)));
    }

    private static LocalDate data(ResultSet rs, String coluna) throws SQLException {
        Date data = rs.getDate(coluna);
        return data == null ? null : data.toLocalDate();
    }

    private ContratoId id(ResultSet rs, int linha) throws SQLException {
        return new ContratoId(rs.getObject("id", UUID.class));
    }
}
