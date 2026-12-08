package br.pucminas.volta.mensageria.outbox;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.JsonEventos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;

/**
 * Section 10.1: "publishing" is writing the event to the outbox, inside the transaction that changed the data.
 * Without a transaction the call fails: an event written alone could announce something that was rolled back.
 */
@Component
public class Publicador {

    private final JdbcTemplate jdbc;
    private final Clock relogio;
    private final String produtor;

    public Publicador(JdbcTemplate jdbc, Clock relogio, @Value("${spring.application.name}") String produtor) {
        this.jdbc = jdbc;
        this.relogio = relogio;
        this.produtor = produtor;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public <T extends Evento> Envelope<T> publicar(T evento, Causa causa) {
        Envelope<T> envelope = Envelope.novo(evento, produtor, causa, relogio.instant());
        jdbc.update("""
                        INSERT INTO outbox (evento_id, topico, chave, tipo, envelope, criado_em)
                        VALUES (?, ?, ?, ?, ?::jsonb, ?)""",
                envelope.eventoId(), envelope.topico().nome(), envelope.chave(), envelope.tipo(),
                JsonEventos.escrever(envelope), Timestamp.from(envelope.ocorridoEm()));
        return envelope;
    }
}
