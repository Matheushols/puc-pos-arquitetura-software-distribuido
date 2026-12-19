package br.pucminas.garagem.vendedores.persistencia;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.garagem.plataforma.cifra.Cifrador;
import br.pucminas.garagem.vendedores.dominio.Reputacao;
import br.pucminas.garagem.vendedores.dominio.TipoVendedor;
import br.pucminas.garagem.vendedores.dominio.Vendedor;
import br.pucminas.garagem.vendedores.dominio.Vendedores;

@Repository
class VendedorRepository implements Vendedores {

    private final JdbcClient jdbc;
    private final Cifrador cifrador;

    VendedorRepository(JdbcClient jdbc, Cifrador cifrador) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
    }

    @Override
    public List<Vendedor> porIds(Collection<UUID> ids) {
        return jdbc.sql("SELECT id, tipo, nome, cidade FROM vendedor WHERE id IN (:ids)").param("ids", ids)
                .query((linha, numero) -> new Vendedor(linha.getObject("id", UUID.class),
                        TipoVendedor.valueOf(linha.getString("tipo")), linha.getString("nome"),
                        linha.getString("cidade")))
                .list();
    }

    @Override
    public Map<UUID, Reputacao> reputacoes(Collection<UUID> vendedores) {
        Map<UUID, Reputacao> reputacoes = new HashMap<>();
        jdbc.sql("""
                SELECT vendedor_id, sum(nota) AS soma, count(*) AS total FROM avaliacao
                WHERE vendedor_id IN (:ids) GROUP BY vendedor_id
                """).param("ids", vendedores)
                .query(linha -> {
                    reputacoes.put(linha.getObject("vendedor_id", UUID.class),
                            Reputacao.de(linha.getLong("soma"), linha.getInt("total")));
                });
        return reputacoes;
    }

    @Override
    @Transactional
    public Map<UUID, String> revelarTelefones(Collection<UUID> vendedores, UUID compradorId) {
        jdbc.sql("""
                INSERT INTO contato_revelado (vendedor_id, comprador_id)
                SELECT id, :comprador FROM vendedor WHERE id IN (:ids)
                ON CONFLICT DO NOTHING
                """).param("comprador", compradorId).param("ids", vendedores).update();
        return telefones(vendedores);
    }

    @Override
    public Map<UUID, String> telefones(Collection<UUID> vendedores) {
        Map<UUID, String> telefones = new HashMap<>();
        jdbc.sql("SELECT id, telefone_cifrado FROM vendedor WHERE id IN (:ids)").param("ids", vendedores)
                .query(linha -> {
                    telefones.put(linha.getObject("id", UUID.class),
                            cifrador.decifrar(linha.getString("telefone_cifrado")));
                });
        return telefones;
    }

    @Override
    public Map<UUID, Integer> contatosRevelados(Collection<UUID> vendedores) {
        Map<UUID, Integer> contatos = new HashMap<>();
        jdbc.sql("""
                SELECT vendedor_id, count(*) AS total FROM contato_revelado
                WHERE vendedor_id IN (:ids) GROUP BY vendedor_id
                """).param("ids", vendedores)
                .query(linha -> {
                    contatos.put(linha.getObject("vendedor_id", UUID.class), linha.getInt("total"));
                });
        return contatos;
    }
}
