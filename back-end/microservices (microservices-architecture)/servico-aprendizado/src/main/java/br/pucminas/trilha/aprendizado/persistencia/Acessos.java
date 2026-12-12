package br.pucminas.trilha.aprendizado.persistencia;

import br.pucminas.trilha.aprendizado.eventos.Origem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/** The local copy of the accesses kept by events: the enrollment usually needs no call to Assinaturas. */
@Repository
public class Acessos {

    private final JdbcTemplate jdbc;

    public Acessos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void conceder(UUID referenciaId, String alunoId, String origem, String cursoId) {
        jdbc.update("""
                INSERT INTO acesso (referencia_id, aluno_id, origem, curso_id, ativo) VALUES (?, ?, ?, ?, true)
                ON CONFLICT (referencia_id) DO UPDATE SET ativo = true""", referenciaId, alunoId, origem, cursoId);
    }

    public void retirar(UUID referenciaId) {
        jdbc.update("UPDATE acesso SET ativo = false WHERE referencia_id = ?", referenciaId);
    }

    /** @return the origin of the access to this course: a purchase of it, or an active subscription */
    public Optional<String> origemDoAcesso(String alunoId, String cursoId) {
        return jdbc.queryForList("""
                SELECT origem FROM acesso WHERE aluno_id = ? AND ativo
                  AND ((origem = ? AND curso_id = ?) OR origem = ?)
                ORDER BY CASE origem WHEN ? THEN 0 ELSE 1 END LIMIT 1""", String.class,
                alunoId, Origem.COMPRA, cursoId, Origem.ASSINATURA, Origem.COMPRA).stream().findFirst();
    }
}
