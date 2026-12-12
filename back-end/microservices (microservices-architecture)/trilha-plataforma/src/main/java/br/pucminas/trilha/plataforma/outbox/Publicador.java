package br.pucminas.trilha.plataforma.outbox;

import br.pucminas.trilha.plataforma.eventos.Envelope;
import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.plataforma.eventos.JsonEventos;
import br.pucminas.trilha.plataforma.rastreamento.Correlacao;
import br.pucminas.trilha.plataforma.rastreamento.Rastreamento;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;

/**
 * Transactional outbox (section 9.3): "publishing" is writing the event in the transaction that changed the data.
 * Without a transaction the call fails: an event written alone could announce something that was rolled back.
 */
public class Publicador {

    private final JdbcTemplate jdbc;
    private final Clock relogio;

    public Publicador(JdbcTemplate jdbc, Clock relogio) {
        this.jdbc = jdbc;
        this.relogio = relogio;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Envelope publicar(Evento evento) {
        Envelope envelope = Envelope.de(evento, Correlacao.atual(), Rastreamento.traceparentAtual(), relogio.instant());
        jdbc.update("""
                        INSERT INTO outbox (evento_id, topico, chave, tipo, envelope, traceparent, criado_em)
                        VALUES (?, ?, ?, ?, ?::jsonb, ?, ?)""",
                envelope.eventoId(), evento.topico(), evento.chave(), envelope.tipo(), JsonEventos.escrever(envelope),
                envelope.traceparent(), Timestamp.from(envelope.ocorridoEm()));
        return envelope;
    }
}
