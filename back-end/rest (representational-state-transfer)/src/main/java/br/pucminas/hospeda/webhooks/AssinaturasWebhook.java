package br.pucminas.hospeda.webhooks;

import br.pucminas.hospeda.dominio.RequisicaoInvalida;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.plataforma.cifra.Cifrador;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** RF07: the partner registers, lists and removes the URLs that receive its booking events. */
@Service
public class AssinaturasWebhook {

    private static final RowMapper<AssinaturaWebhook> ASSINATURA = (rs, n) -> {
        Timestamp suspensa = rs.getTimestamp("suspensa_ate");
        return new AssinaturaWebhook(rs.getObject("id", UUID.class), rs.getString("parceiro_id"),
                rs.getString("url"), new TreeSet<>(Arrays.asList(rs.getString("eventos").split(","))),
                rs.getTimestamp("criada_em").toInstant(), rs.getInt("falhas_seguidas"),
                suspensa == null ? null : suspensa.toInstant());
    };

    private final JdbcClient jdbc;
    private final Cifrador cifrador;
    private final ValidadorDeUrl validador;
    private final Clock relogio;

    AssinaturasWebhook(JdbcClient jdbc, Cifrador cifrador, ValidadorDeUrl validador, Clock relogio) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
        this.validador = validador;
        this.relogio = relogio;
    }

    /** The subscription and its secret: the only moment the secret leaves the server. */
    public record NovaAssinatura(AssinaturaWebhook assinatura, String segredo) {
    }

    @Transactional
    public NovaAssinatura cadastrar(String parceiroId, String url, List<String> eventos) {
        validador.validar(url);
        Set<String> nomes = validarEventos(eventos);
        String segredo = AssinadorHmac.novoSegredo();
        AssinaturaWebhook assinatura = new AssinaturaWebhook(UUID.randomUUID(), parceiroId, url, nomes,
                relogio.instant(), 0, null);
        jdbc.sql("""
                        INSERT INTO assinatura_webhook (id, parceiro_id, url, eventos, segredo_cifrado, criada_em)
                        VALUES (?, ?, ?, ?, ?, ?)""")
                .params(assinatura.id(), parceiroId, url, String.join(",", nomes), cifrador.cifrar(segredo),
                        Timestamp.from(assinatura.criadaEm()))
                .update();
        return new NovaAssinatura(assinatura, segredo);
    }

    public List<AssinaturaWebhook> doParceiro(String parceiroId) {
        return jdbc.sql("SELECT * FROM assinatura_webhook WHERE parceiro_id = ? ORDER BY criada_em, id")
                .param(parceiroId).query(ASSINATURA).list();
    }

    public AssinaturaWebhook buscar(String parceiroId, UUID id) {
        return jdbc.sql("SELECT * FROM assinatura_webhook WHERE parceiro_id = ? AND id = ?").params(parceiroId, id)
                .query(ASSINATURA).optional()
                .orElseThrow(() -> new RecursoInexistente("Assinatura de webhook não encontrada."));
    }

    /** DELETE is idempotent: removing what is already gone still answers 204. */
    @Transactional
    public void remover(String parceiroId, UUID id) {
        jdbc.sql("DELETE FROM assinatura_webhook WHERE parceiro_id = ? AND id = ?").params(parceiroId, id).update();
    }

    private static Set<String> validarEventos(List<String> eventos) {
        if (eventos == null || eventos.isEmpty()) {
            throw new RequisicaoInvalida("Informe pelo menos um evento.");
        }
        Set<String> nomes = new LinkedHashSet<>();
        for (String evento : eventos) {
            EventoReserva.porNome(evento).orElseThrow(() -> new EventoDesconhecido(evento));
            nomes.add(evento);
        }
        return new TreeSet<>(nomes);
    }

    /** Unknown event name in a subscription. */
    public static class EventoDesconhecido extends RequisicaoInvalida {

        public EventoDesconhecido(String evento) {
            super("Evento desconhecido: %s. Os eventos são reserva.criada, reserva.alterada e reserva.cancelada."
                    .formatted(evento));
        }
    }
}
