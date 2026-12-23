package br.coop.sol.geracao.interno;

import br.coop.sol.geracao.Usina;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeUsinas {

    private final JdbcClient jdbc;

    RepositorioDeUsinas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** False when the name is taken. */
    public boolean incluir(Usina usina) {
        return jdbc.sql("""
                        INSERT INTO geracao.usina (id, nome, potencia_kwp, distribuidora, conexao, fator_capacidade)
                        VALUES (?, ?, ?, ?, ?, ?)
                        ON CONFLICT (nome) DO NOTHING""")
                .params(usina.id(), usina.nome(), usina.potenciaKwp(), usina.distribuidora(), usina.conexao(),
                        usina.fatorCapacidade())
                .update() == 1;
    }

    public Optional<Usina> buscar(UUID id) {
        return jdbc.sql("SELECT * FROM geracao.usina WHERE id = ?").param(id).query(Usina.class).optional();
    }

    public List<Usina> todas() {
        return jdbc.sql("SELECT * FROM geracao.usina ORDER BY nome").query(Usina.class).list();
    }
}
