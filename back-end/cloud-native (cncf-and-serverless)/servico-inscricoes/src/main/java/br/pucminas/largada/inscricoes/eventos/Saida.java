package br.pucminas.largada.inscricoes.eventos;

import br.pucminas.largada.plataforma.eventos.Eventos;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.UncheckedIOException;
import java.util.List;

/**
 * Outbox: the event is written with the change, in the same transaction, and a loop publishes it afterwards. A
 * confirmation is never lost between the database and JetStream, and the id makes a repetition harmless.
 */
@Component
public class Saida {

    private static final int LOTE = 200;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final Eventos eventos;
    private final TransactionTemplate transacao;

    Saida(JdbcTemplate jdbc, ObjectMapper json, Eventos eventos, TransactionTemplate transacao) {
        this.jdbc = jdbc;
        this.json = json;
        this.eventos = eventos;
        this.transacao = transacao;
    }

    /** Must run inside the transaction of the change. */
    public void registrar(String assunto, String id, Object dados) {
        try {
            jdbc.update("INSERT INTO saida (id, assunto, dados) VALUES (?, ?, ?::jsonb) ON CONFLICT (id) DO NOTHING",
                    id, assunto, json.writeValueAsString(dados));
        } catch (JsonProcessingException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    @Scheduled(fixedDelay = 300)
    void publicarPendentes() {
        Integer publicados;
        do {
            publicados = transacao.execute(estado -> publicarLote());
        } while (publicados != null && publicados == LOTE);
    }

    private int publicarLote() {
        List<Eventos.Envio> lote = jdbc.query("""
                SELECT id, assunto, dados FROM saida ORDER BY criada_em LIMIT ? FOR UPDATE SKIP LOCKED""",
                (l, n) -> new Eventos.Envio(l.getString("assunto"), l.getString("id"), arvore(l.getString("dados"))), LOTE);
        if (lote.isEmpty()) {
            return 0;
        }
        eventos.publicarTodos(lote);
        jdbc.update("DELETE FROM saida WHERE id = ANY (?)", (Object) lote.stream().map(Eventos.Envio::id).toArray(String[]::new));
        return lote.size();
    }

    private JsonNode arvore(String texto) {
        try {
            return json.readTree(texto);
        } catch (JsonProcessingException erro) {
            throw new UncheckedIOException(erro);
        }
    }
}
