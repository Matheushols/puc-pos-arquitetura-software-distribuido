package br.pucminas.trilha.assinaturas.persistencia;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

/** Local copy of the courses kept by catalog events: only the price and whether the course is on sale. */
@Repository
public class CursosAVenda {

    private final JdbcTemplate jdbc;

    public CursosAVenda(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Older versions arriving late do not overwrite newer ones. */
    public void publicar(String cursoId, int versao, String titulo, BigDecimal preco) {
        jdbc.update("""
                INSERT INTO curso_a_venda (curso_id, titulo, preco, versao, publicado) VALUES (?, ?, ?, ?, true)
                ON CONFLICT (curso_id) DO UPDATE SET titulo = EXCLUDED.titulo, preco = EXCLUDED.preco,
                    versao = EXCLUDED.versao, publicado = true
                WHERE curso_a_venda.versao <= EXCLUDED.versao""", cursoId, titulo, preco, versao);
    }

    public void retirar(String cursoId) {
        jdbc.update("UPDATE curso_a_venda SET publicado = false WHERE curso_id = ?", cursoId);
    }

    public Optional<BigDecimal> precoSePublicado(String cursoId) {
        return jdbc.queryForList("SELECT preco FROM curso_a_venda WHERE curso_id = ? AND publicado", BigDecimal.class,
                cursoId).stream().findFirst();
    }

    public boolean publicado(String cursoId) {
        return precoSePublicado(cursoId).isPresent();
    }
}
