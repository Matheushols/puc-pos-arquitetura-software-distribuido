package br.pucminas.bloco.adaptadores.saida.jdbc;

import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.Encargos;
import br.pucminas.bloco.entidades.ItemAdicional;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.StatusCobranca;
import br.pucminas.bloco.entidades.UnidadeId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Charges and their additional items. An item belongs to a unit while it waits for the next charge
 * ({@code cobranca_id} empty) and to the charge once it is billed (RN13).
 */
@Repository
public class RepositorioCobrancasJdbc implements RepositorioCobrancas {

    private static final String DA_UNIDADE = "select * from cobranca where unidade_id = :unidade "
            + "order by competencia desc";
    private static final String DO_CONDOMINIO = """
            select c.* from cobranca c join unidade u on u.id = c.unidade_id
            where u.condominio_id = :condominio
            """;

    private final JdbcClient jdbc;

    public RepositorioCobrancasJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(Cobranca cobranca) {
        int atualizadas = jdbc.sql("""
                        update cobranca set status = :status, pago_em = :pagoEm, valor_pago = :valorPago,
                            dias_atraso = :dias, multa = :multa, juros = :juros
                        where id = :id
                        """)
                .param("status", cobranca.status().name())
                .param("pagoEm", cobranca.pagoEm())
                .param("valorPago", Colunas.valor(cobranca.valorPago()))
                .param("dias", cobranca.encargos().diasDeAtraso())
                .param("multa", Colunas.valor(cobranca.encargos().multa()))
                .param("juros", Colunas.valor(cobranca.encargos().juros()))
                .param("id", cobranca.id().valor())
                .update();
        if (atualizadas == 0) inserir(cobranca);
    }

    private void inserir(Cobranca cobranca) {
        jdbc.sql("""
                        insert into cobranca (id, unidade_id, competencia, principal, vencimento, nosso_numero,
                                              linha_digitavel, status, dias_atraso, multa, juros)
                        values (:id, :unidade, :competencia, :principal, :vencimento, :nossoNumero,
                                :linhaDigitavel, :status, 0, 0, 0)
                        """)
                .param("id", cobranca.id().valor())
                .param("unidade", cobranca.unidade().valor())
                .param("competencia", cobranca.competencia().toString())
                .param("principal", Colunas.valor(cobranca.principal()))
                .param("vencimento", cobranca.vencimento())
                .param("nossoNumero", cobranca.nossoNumero())
                .param("linhaDigitavel", cobranca.linhaDigitavel())
                .param("status", cobranca.status().name())
                .update();
        cobranca.adicionais().forEach(item -> jdbc.sql("update item_adicional set cobranca_id = :cobranca where id = :id")
                .param("cobranca", cobranca.id().valor()).param("id", item.id()).update());
    }

    @Override
    public Optional<Cobranca> porNossoNumeroParaAtualizar(String nossoNumero) {
        return comItens(jdbc.sql("select * from cobranca where nosso_numero = :nossoNumero for update")
                .param("nossoNumero", nossoNumero).query(Linha::de).list()).stream().findFirst();
    }

    @Override
    public List<Cobranca> daUnidade(UnidadeId unidade) {
        return comItens(jdbc.sql(DA_UNIDADE).param("unidade", unidade.valor()).query(Linha::de).list());
    }

    @Override
    public List<Cobranca> daCompetencia(CondominioId condominio, Competencia competencia) {
        return comItens(jdbc.sql(DO_CONDOMINIO + " and c.competencia = :competencia")
                .param("condominio", condominio.valor()).param("competencia", competencia.toString())
                .query(Linha::de).list());
    }

    @Override
    public List<Cobranca> emAberto(CondominioId condominio) {
        return comItens(jdbc.sql(DO_CONDOMINIO + " and c.status = 'EMITIDA'")
                .param("condominio", condominio.valor()).query(Linha::de).list());
    }

    @Override
    public List<ItemAdicional> itensPendentes(UnidadeId unidade) {
        return jdbc.sql("select * from item_adicional where unidade_id = :unidade and cobranca_id is null order by id")
                .param("unidade", unidade.valor()).query(RepositorioCobrancasJdbc::item).list();
    }

    @Override
    public void adicionarItemPendente(UnidadeId unidade, ItemAdicional item) {
        jdbc.sql("""
                        insert into item_adicional (id, unidade_id, reserva_id, descricao, valor)
                        values (:id, :unidade, :reserva, :descricao, :valor)
                        """)
                .param("id", item.id())
                .param("unidade", unidade.valor())
                .param("reserva", item.reserva() == null ? null : item.reserva().valor())
                .param("descricao", item.descricao())
                .param("valor", Colunas.valor(item.valor()))
                .update();
    }

    @Override
    public boolean removerItemPendenteDaReserva(ReservaId reserva) {
        return jdbc.sql("delete from item_adicional where reserva_id = :reserva and cobranca_id is null and valor > 0")
                .param("reserva", reserva.valor()).update() > 0;
    }

    /** Reads the items of all the charges in one query. */
    private List<Cobranca> comItens(List<Linha> linhas) {
        if (linhas.isEmpty()) return List.of();
        Map<UUID, List<ItemAdicional>> itens = jdbc.sql("""
                        select * from item_adicional where cobranca_id = any(:ids) order by descricao
                        """)
                .param("ids", linhas.stream().map(Linha::id).toArray(UUID[]::new))
                .query((rs, n) -> Map.entry(Colunas.uuid(rs, "cobranca_id"), item(rs, n))).list().stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return linhas.stream().map(l -> l.cobranca(itens.getOrDefault(l.id(), List.of()))).toList();
    }

    private static ItemAdicional item(ResultSet rs, int linha) throws SQLException {
        UUID reserva = Colunas.uuid(rs, "reserva_id");
        return new ItemAdicional(Colunas.uuid(rs, "id"), reserva == null ? null : new ReservaId(reserva),
                rs.getString("descricao"), Colunas.dinheiro(rs, "valor"));
    }

    /** A charge row, before its items are read. */
    private record Linha(UUID id, UnidadeId unidade, Competencia competencia, Dinheiro principal,
                         LocalDate vencimento, StatusCobranca status, String nossoNumero,
                         String linhaDigitavel, LocalDate pagoEm, Dinheiro valorPago, Encargos encargos) {

        static Linha de(ResultSet rs, int linha) throws SQLException {
            return new Linha(Colunas.uuid(rs, "id"), new UnidadeId(Colunas.uuid(rs, "unidade_id")),
                    Colunas.competencia(rs, "competencia"), Colunas.dinheiro(rs, "principal"),
                    Colunas.data(rs, "vencimento"), StatusCobranca.valueOf(rs.getString("status")),
                    rs.getString("nosso_numero"), rs.getString("linha_digitavel"), Colunas.data(rs, "pago_em"),
                    Colunas.dinheiro(rs, "valor_pago"), new Encargos(rs.getInt("dias_atraso"),
                    Colunas.dinheiro(rs, "multa"), Colunas.dinheiro(rs, "juros")));
        }

        Cobranca cobranca(List<ItemAdicional> itens) {
            return Cobranca.reconstituir(new CobrancaId(id), unidade, competencia, principal, itens, vencimento,
                    status, nossoNumero, linhaDigitavel, pagoEm, valorPago, encargos);
        }
    }
}
