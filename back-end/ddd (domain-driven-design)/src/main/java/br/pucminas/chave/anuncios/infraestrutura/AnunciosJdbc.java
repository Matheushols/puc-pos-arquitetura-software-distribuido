package br.pucminas.chave.anuncios.infraestrutura;

import br.pucminas.chave.anuncios.dominio.Anuncio;
import br.pucminas.chave.anuncios.dominio.Anuncios;
import br.pucminas.chave.anuncios.dominio.Caracteristicas;
import br.pucminas.chave.anuncios.dominio.ImovelJaAnunciado;
import br.pucminas.chave.anuncios.dominio.StatusAnuncio;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Endereco;
import br.pucminas.chave.comum.PessoaId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** {@link Anuncios} on the {@code anuncios} schema, with plain SQL: the domain class has no mapping annotation. */
@Repository
class AnunciosJdbc implements Anuncios {

    private static final String COLUNAS = """
            id, proprietario_id, logradouro, bairro, cidade, quartos, area_m2, valor_pedido, status, contrato_id,
            versao""";

    private final JdbcClient jdbc;

    AnunciosJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Anuncio> porId(AnuncioId id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM anuncios.anuncio WHERE id = ?")
                .param(id.valor()).query(this::mapear).optional();
    }

    @Override
    public boolean existeAtivoNoEndereco(Endereco endereco) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM anuncios.anuncio
                         WHERE lower(logradouro) = lower(?) AND lower(bairro) = lower(?) AND lower(cidade) = lower(?)
                           AND status <> 'RETIRADO')""")
                .params(endereco.logradouro(), endereco.bairro(), endereco.cidade())
                .query(Boolean.class).single();
    }

    @Override
    public List<Anuncio> disponiveis(String cidade, Integer quartosMinimos) {
        return jdbc.sql("SELECT " + COLUNAS + """
                         FROM anuncios.anuncio
                        WHERE status = 'DISPONIVEL'
                          AND (CAST(:cidade AS varchar) IS NULL OR lower(cidade) = lower(:cidade))
                          AND (CAST(:quartos AS integer) IS NULL OR quartos >= :quartos)
                        ORDER BY valor_pedido""")
                .param("cidade", cidade).param("quartos", quartosMinimos)
                .query(this::mapear).list();
    }

    @Override
    public void salvar(Anuncio anuncio) {
        try {
            if (anuncio.versao() == 0) inserir(anuncio);
            else atualizar(anuncio);
        } catch (DuplicateKeyException e) {
            throw new ImovelJaAnunciado();
        }
    }

    private void inserir(Anuncio a) {
        jdbc.sql("""
                        INSERT INTO anuncios.anuncio (id, proprietario_id, logradouro, bairro, cidade, quartos, area_m2,
                                                      valor_pedido, status, contrato_id, versao)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)""")
                .params(a.id().valor(), a.proprietario().valor(), a.endereco().logradouro(), a.endereco().bairro(),
                        a.endereco().cidade(), a.caracteristicas().quartos(), a.caracteristicas().areaM2(),
                        a.valorPedido().valor(), a.status().name(), contrato(a))
                .update();
    }

    private void atualizar(Anuncio a) {
        int linhas = jdbc.sql("""
                        UPDATE anuncios.anuncio SET valor_pedido = ?, status = ?, contrato_id = ?, versao = versao + 1
                         WHERE id = ? AND versao = ?""")
                .params(a.valorPedido().valor(), a.status().name(), contrato(a), a.id().valor(), a.versao())
                .update();
        if (linhas == 0) throw new OptimisticLockingFailureException("Anúncio " + a.id() + " mudou");
    }

    private static UUID contrato(Anuncio a) {
        return a.contratoId() == null ? null : a.contratoId().valor();
    }

    private Anuncio mapear(ResultSet rs, int linha) throws SQLException {
        UUID contrato = rs.getObject("contrato_id", UUID.class);
        return Anuncio.reconstituir(
                new AnuncioId(rs.getObject("id", UUID.class)),
                new PessoaId(rs.getObject("proprietario_id", UUID.class)),
                new Endereco(rs.getString("logradouro"), rs.getString("bairro"), rs.getString("cidade")),
                new Caracteristicas(rs.getInt("quartos"), rs.getBigDecimal("area_m2")),
                Dinheiro.de(rs.getBigDecimal("valor_pedido")),
                StatusAnuncio.valueOf(rs.getString("status")),
                contrato == null ? null : new ContratoId(contrato),
                rs.getLong("versao"));
    }
}
