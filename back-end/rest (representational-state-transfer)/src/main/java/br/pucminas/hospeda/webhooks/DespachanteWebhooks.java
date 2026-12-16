package br.pucminas.hospeda.webhooks;

import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import br.pucminas.hospeda.plataforma.cifra.Cifrador;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sends the deliveries of the outbox (section 16.2). A failed delivery waits 1 min, 5 min, 30 min, 2 h, 12 h and
 * 24 h before each new attempt and is then given up, with an e-mail to the partner. A URL that fails 10 times in
 * a row is suspended for 10 minutes (circuit breaker) without spending the attempts of its deliveries.
 */
@Component
public class DespachanteWebhooks {

    private static final Logger log = LoggerFactory.getLogger(DespachanteWebhooks.class);

    private final BancoDosWebhooks.AcessoAoBancoDosWebhooks banco;
    private final Cifrador cifrador;
    private final ValidadorDeUrl validador;
    private final AvisoAoParceiro aviso;
    private final Clock relogio;
    private final PropriedadesHospeda.Webhooks config;
    private final RestClient http;
    private final MeterRegistry metricas;

    DespachanteWebhooks(BancoDosWebhooks.AcessoAoBancoDosWebhooks banco, Cifrador cifrador,
                        ValidadorDeUrl validador, AvisoAoParceiro aviso, Clock relogio,
                        PropriedadesHospeda propriedades, MeterRegistry metricas) {
        this.metricas = metricas;
        this.banco = banco;
        this.cifrador = cifrador;
        this.validador = validador;
        this.aviso = aviso;
        this.relogio = relogio;
        this.config = propriedades.webhooks();
        this.http = RestClient.builder().requestFactory(fabricaHttp()).build();
    }

    /** One round: the due deliveries, oldest first. Returns how many were attempted. */
    public int despacharPendentes() {
        Integer tentadas = banco.transacao().execute(status -> despacharLote(relogio.instant()));
        return tentadas == null ? 0 : tentadas;
    }

    private int despacharLote(Instant agora) {
        List<Pendente> pendentes = banco.jdbc().sql("""
                        SELECT e.id, e.assinatura_id, e.evento, e.corpo, e.tentativas, a.url, a.segredo_cifrado,
                               a.parceiro_id, a.falhas_seguidas, a.suspensa_ate
                          FROM entrega_webhook e JOIN assinatura_webhook a ON a.id = e.assinatura_id
                         WHERE e.status IN ('PENDENTE', 'AGUARDANDO_NOVA_TENTATIVA')
                           AND e.proxima_tentativa <= ?
                         ORDER BY e.proxima_tentativa, e.criada_em
                         LIMIT ?
                           FOR UPDATE OF e SKIP LOCKED""")
                .params(Timestamp.from(agora), config.lote())
                .query((rs, n) -> pendente(rs)).list();
        Map<UUID, Disjuntor> disjuntores = new HashMap<>();
        int tentadas = 0;
        for (Pendente entrega : pendentes) {
            Disjuntor disjuntor = disjuntores.computeIfAbsent(entrega.assinaturaId(),
                    id -> new Disjuntor(entrega.falhasSeguidas(), entrega.suspensaAte()));
            if (disjuntor.aberto(agora)) {
                adiar(entrega, disjuntor.suspensaAte());
                continue;
            }
            tentadas++;
            Integer statusHttp = enviar(entrega, agora);
            if (statusHttp != null && statusHttp >= 200 && statusHttp < 300) {
                marcarEntregue(entrega, statusHttp, agora);
                disjuntor.sucesso();
            } else {
                registrarFalha(entrega, statusHttp, agora);
                disjuntor.falha(agora, config.falhasParaAbrirDisjuntor(), config.pausaDoDisjuntor());
            }
            salvar(entrega.assinaturaId(), disjuntor);
        }
        return tentadas;
    }

    private Integer enviar(Pendente entrega, Instant agora) {
        try {
            URI destino = validador.validar(entrega.url());
            String segredo = cifrador.decifrar(entrega.segredoCifrado());
            return http.post().uri(destino)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Hospeda-Evento", entrega.evento())
                    .header("Hospeda-Entrega", entrega.id().toString())
                    .header("Hospeda-Assinatura", AssinadorHmac.assinar(segredo, agora, entrega.corpo()))
                    .body(entrega.corpo())
                    .exchange((requisicao, resposta) -> resposta.getStatusCode().value());
        } catch (UrlNaoPermitida | org.springframework.web.client.RestClientException e) {
            log.info("Webhook {} para {} falhou: {}", entrega.id(), entrega.parceiroId(), e.getMessage());
            return null;
        }
    }

    private void marcarEntregue(Pendente entrega, int statusHttp, Instant agora) {
        banco.jdbc().sql("""
                        UPDATE entrega_webhook
                           SET status = 'ENTREGUE', tentativas = tentativas + 1, ultimo_status_http = ?,
                               entregue_em = ?
                         WHERE id = ?""")
                .params(statusHttp, Timestamp.from(agora), entrega.id())
                .update();
        contar(entrega, "entregue");
    }

    private void registrarFalha(Pendente entrega, Integer statusHttp, Instant agora) {
        int tentativas = entrega.tentativas() + 1;
        List<Duration> esperas = config.esperas();
        if (tentativas > esperas.size()) {
            banco.jdbc().sql("""
                            UPDATE entrega_webhook SET status = 'DESISTIDA', tentativas = ?, ultimo_status_http = ?
                             WHERE id = ?""")
                    .params(tentativas, statusHttp, entrega.id())
                    .update();
            aviso.entregaDesistida(entrega.parceiroId(), entrega.url(), entrega.evento(), tentativas);
            contar(entrega, "desistida");
            return;
        }
        banco.jdbc().sql("""
                        UPDATE entrega_webhook
                           SET status = 'AGUARDANDO_NOVA_TENTATIVA', tentativas = ?, ultimo_status_http = ?,
                               proxima_tentativa = ?
                         WHERE id = ?""")
                .params(tentativas, statusHttp, Timestamp.from(agora.plus(esperas.get(tentativas - 1))),
                        entrega.id())
                .update();
    }

    private void contar(Pendente entrega, String resultado) {
        metricas.counter("hospeda.webhooks.entregas", "parceiro", entrega.parceiroId(), "resultado", resultado)
                .increment();
    }

    /** While the URL's circuit is open, the delivery waits without spending an attempt. */
    private void adiar(Pendente entrega, Instant ate) {
        banco.jdbc().sql("""
                        UPDATE entrega_webhook SET status = 'AGUARDANDO_NOVA_TENTATIVA', proxima_tentativa = ?
                         WHERE id = ?""")
                .params(Timestamp.from(ate), entrega.id())
                .update();
    }

    private void salvar(UUID assinaturaId, Disjuntor disjuntor) {
        banco.jdbc().sql("UPDATE assinatura_webhook SET falhas_seguidas = ?, suspensa_ate = ? WHERE id = ?")
                .params(disjuntor.falhasSeguidas(),
                        disjuntor.suspensaAte() == null ? null : Timestamp.from(disjuntor.suspensaAte()),
                        assinaturaId)
                .update();
    }

    private SimpleClientHttpRequestFactory fabricaHttp() {
        // HttpURLConnection never follows redirects on POST (section 19, API7).
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(2));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        return fabrica;
    }

    private static Pendente pendente(ResultSet rs) throws SQLException {
        Timestamp suspensa = rs.getTimestamp("suspensa_ate");
        return new Pendente(rs.getObject("id", UUID.class), rs.getObject("assinatura_id", UUID.class),
                rs.getString("evento"), rs.getString("corpo"), rs.getInt("tentativas"), rs.getString("url"),
                rs.getString("segredo_cifrado"), rs.getString("parceiro_id"), rs.getInt("falhas_seguidas"),
                suspensa == null ? null : suspensa.toInstant());
    }

    private record Pendente(UUID id, UUID assinaturaId, String evento, String corpo, int tentativas, String url,
                            String segredoCifrado, String parceiroId, int falhasSeguidas, Instant suspensaAte) {
    }

    /** The state of one URL's circuit during a round. */
    private static final class Disjuntor {

        private int falhasSeguidas;
        private Instant suspensaAte;

        Disjuntor(int falhasSeguidas, Instant suspensaAte) {
            this.falhasSeguidas = falhasSeguidas;
            this.suspensaAte = suspensaAte;
        }

        boolean aberto(Instant agora) {
            return suspensaAte != null && agora.isBefore(suspensaAte);
        }

        void sucesso() {
            falhasSeguidas = 0;
            suspensaAte = null;
        }

        void falha(Instant agora, int limite, Duration pausa) {
            falhasSeguidas++;
            if (falhasSeguidas >= limite) {
                suspensaAte = agora.plus(pausa);
                falhasSeguidas = 0;
            }
        }

        int falhasSeguidas() {
            return falhasSeguidas;
        }

        Instant suspensaAte() {
            return suspensaAte;
        }
    }
}
