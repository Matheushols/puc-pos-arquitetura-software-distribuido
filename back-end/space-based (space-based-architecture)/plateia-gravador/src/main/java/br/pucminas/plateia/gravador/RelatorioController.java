package br.pucminas.plateia.gravador;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/**
 * RF11: sales by sector read from the database, never from the grid, so heavy queries do not compete with the sale
 * for memory. dadosAte tells how far behind the grid the database is (section 15.9).
 */
@RestController
@io.swagger.v3.oas.annotations.tags.Tag(name = "Relatório", description = "RF11, para a produtora")
public class RelatorioController {

    private final JdbcTemplate jdbc;
    private final String chaveProdutora;

    public RelatorioController(JdbcTemplate jdbc, @Value("${plateia.chave-produtora}") String chaveProdutora) {
        this.jdbc = jdbc;
        this.chaveProdutora = chaveProdutora;
    }

    public record Relatorio(String show, Instant dadosAte, List<LinhaSetor> setores) {
    }

    public record LinhaSetor(String setor, long vendidos, long reservados) {
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "Vendas por setor, lido do banco (RF11)", description = "dadosAte mostra quanto o banco está atrás da grade.")
    @GetMapping("/api/v1/shows/{id}/relatorio")
    Relatorio relatorio(@PathVariable String id,
                        @io.swagger.v3.oas.annotations.Parameter(hidden = true) @RequestHeader(value = "X-Chave-Produtora", required = false) String chave) {
        if (chave == null || !MessageDigest.isEqual(chave.getBytes(StandardCharsets.UTF_8),
                chaveProdutora.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Envie a chave da produtora.");
        }
        List<String> nome = jdbc.queryForList("SELECT nome FROM show WHERE id = ?", String.class, id);
        if (nome.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Show não encontrado no banco.");
        }
        Timestamp dadosAte = jdbc.queryForObject("SELECT max(ocorrida_em) FROM mudanca_aplicada", Timestamp.class);
        List<LinhaSetor> setores = jdbc.query("""
                SELECT s.nome,
                       count(i.id) FILTER (WHERE r.estado = 'PAGA')  AS vendidos,
                       count(i.id) FILTER (WHERE r.estado = 'ATIVA') AS reservados
                  FROM setor s
                  LEFT JOIN reserva r ON r.setor_id = s.id
                  LEFT JOIN item_reserva i ON i.reserva_id = r.id
                 WHERE s.show_id = ?
                 GROUP BY s.id, s.nome
                 ORDER BY s.id""",
                (linha, n) -> new LinhaSetor(linha.getString(1), linha.getLong(2), linha.getLong(3)), id);
        return new Relatorio(nome.getFirst(), dadosAte == null ? null : dadosAte.toInstant(), setores);
    }
}
