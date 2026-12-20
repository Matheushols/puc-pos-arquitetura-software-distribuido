package br.pucminas.martelo.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.martelo.aplicacao.portas.Compradores;
import br.pucminas.martelo.dominio.Comprador;

@Repository
class CompradorRepository implements Compradores {

    private final JdbcClient jdbc;
    private final Cifrador cifrador;

    CompradorRepository(JdbcClient jdbc, Cifrador cifrador) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
    }

    @Override
    public Optional<Comprador> porUsuario(UUID usuarioId) {
        return jdbc.sql("SELECT id, usuario_keycloak, nome, cidade_uf FROM comprador WHERE usuario_keycloak = :usuario")
                .param("usuario", usuarioId).query(CompradorRepository::ler).optional();
    }

    @Override
    public Optional<String> travarDocumento(UUID usuarioId) {
        return jdbc.sql("""
                SELECT documento_cifrado FROM comprador
                WHERE usuario_keycloak = :usuario AND documento_cifrado IS NOT NULL FOR NO KEY UPDATE
                """).param("usuario", usuarioId).query(String.class).optional().map(cifrador::decifrar);
    }

    @Override
    public Comprador salvar(UUID usuarioId, String nome, String documento, String cidadeUf) {
        return jdbc.sql("""
                INSERT INTO comprador (id, usuario_keycloak, nome, documento_cifrado, cidade_uf)
                VALUES (:id, :usuario, :nome, :documento, :cidade)
                ON CONFLICT (usuario_keycloak) DO UPDATE
                SET nome = excluded.nome, documento_cifrado = excluded.documento_cifrado,
                    cidade_uf = excluded.cidade_uf
                RETURNING id, usuario_keycloak, nome, cidade_uf
                """)
                .param("id", UUID.randomUUID()).param("usuario", usuarioId).param("nome", nome)
                .param("documento", cifrador.cifrar(documento)).param("cidade", cidadeUf)
                .query(CompradorRepository::ler).single();
    }

    private static Comprador ler(ResultSet linha, int numero) throws SQLException {
        return new Comprador(Colunas.uuid(linha, "id"), Colunas.uuid(linha, "usuario_keycloak"),
                linha.getString("nome"), linha.getString("cidade_uf"));
    }
}
