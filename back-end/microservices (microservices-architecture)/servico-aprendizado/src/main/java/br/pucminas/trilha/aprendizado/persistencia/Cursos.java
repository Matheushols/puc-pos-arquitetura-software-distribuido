package br.pucminas.trilha.aprendizado.persistencia;

import br.pucminas.trilha.aprendizado.dominio.EstruturaDoCurso;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** The local copy of the course structure (section 10.3). Older versions arriving late are ignored. */
@Repository
public class Cursos {

    private final JdbcTemplate jdbc;

    public Cursos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void publicar(EstruturaDoCurso curso) {
        int alterados = jdbc.update("""
                        INSERT INTO curso (curso_id, versao, titulo, instrutor_nome, publicado) VALUES (?, ?, ?, ?, true)
                        ON CONFLICT (curso_id) DO UPDATE SET versao = EXCLUDED.versao, titulo = EXCLUDED.titulo,
                            instrutor_nome = EXCLUDED.instrutor_nome, publicado = true
                        WHERE curso.versao <= EXCLUDED.versao""",
                curso.cursoId(), curso.versao(), curso.titulo(), curso.instrutorNome());
        if (alterados == 0) {
            return;
        }
        jdbc.update("DELETE FROM aula WHERE curso_id = ?", curso.cursoId());
        jdbc.batchUpdate("INSERT INTO aula (curso_id, aula_id, ordem, duracao_segundos) VALUES (?, ?, ?, ?)",
                curso.aulas().stream()
                        .map(a -> new Object[]{curso.cursoId(), a.aulaId(), a.ordem(), a.duracaoSegundos()})
                        .toList());
    }

    public void despublicar(String cursoId) {
        jdbc.update("UPDATE curso SET publicado = false WHERE curso_id = ?", cursoId);
    }

    public Optional<EstruturaDoCurso> buscar(String cursoId) {
        List<EstruturaDoCurso.Aula> aulas = jdbc.query(
                "SELECT aula_id, ordem, duracao_segundos FROM aula WHERE curso_id = ? ORDER BY ordem",
                (rs, n) -> new EstruturaDoCurso.Aula(rs.getString(1), rs.getInt(2), rs.getInt(3)), cursoId);
        return jdbc.query("SELECT * FROM curso WHERE curso_id = ?", (rs, n) -> new EstruturaDoCurso(
                rs.getString("curso_id"), rs.getInt("versao"), rs.getString("titulo"),
                rs.getString("instrutor_nome"), rs.getBoolean("publicado"), aulas), cursoId).stream().findFirst();
    }
}
