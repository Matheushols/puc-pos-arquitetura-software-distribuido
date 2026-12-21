package br.pucminas.largada.resultados.eventos;

import br.pucminas.largada.plataforma.eventos.Broker;
import br.pucminas.largada.plataforma.eventos.EventoNaoPublicadoException;
import br.pucminas.largada.plataforma.objetos.Armazenamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * RF10: one CloudEvent br.largada.resultado.oficializado per runner, so the function Certificado scales with the
 * number of PDFs to make (section 18.5).
 */
@Component
public class Certificados {

    public static final String BALDE = "certificados";
    private static final Logger LOG = LoggerFactory.getLogger(Certificados.class);
    private static final int LOTE = 200;

    private final JdbcTemplate jdbc;
    private final Broker broker;
    private final Armazenamento armazenamento;
    private final TransactionTemplate transacao;

    Certificados(JdbcTemplate jdbc, Broker broker, Armazenamento armazenamento, TransactionTemplate transacao) {
        this.jdbc = jdbc;
        this.broker = broker;
        this.armazenamento = armazenamento;
        this.transacao = transacao;
    }

    @EventListener(ApplicationReadyEvent.class)
    void prepararBalde() {
        armazenamento.garantirBalde(BALDE);
    }

    record Pedido(UUID inscricaoId, UUID provaId, String prova, String cidade, String data, int distanciaM,
                  int numeroPeito, String nomeCifrado, String categoria, Integer tempoBrutoMs, Integer tempoLiquidoMs,
                  Integer posicaoGeral, Integer posicaoCategoria, String chave) {
    }

    @Scheduled(fixedDelay = 1_000)
    void enviarPendentes() {
        Integer enviados;
        do {
            enviados = transacao.execute(estado -> enviarLote());
        } while (enviados != null && enviados == LOTE);
    }

    /** In parallel, with virtual threads: the broker answers each one, and the batch commits when all did. */
    private int enviarLote() {
        List<Pedido> lote = jdbc.query("""
                SELECT c.inscricao_id, p.prova_id, pr.nome, pr.cidade, to_char(pr.largada AT TIME ZONE 'America/Sao_Paulo', 'DD/MM/YYYY') AS data,
                       (SELECT max(distancia_m) FROM ponto_controle WHERE prova_id = pr.id) AS distancia_m,
                       p.numero_peito, p.nome_cifrado, p.categoria, r.tempo_bruto_ms, r.tempo_liquido_ms,
                       r.posicao_geral, r.posicao_categoria
                  FROM certificado_pendente c
                  JOIN resultado r ON r.inscricao_id = c.inscricao_id
                  JOIN participante p ON p.inscricao_id = c.inscricao_id
                  JOIN prova pr ON pr.id = p.prova_id
                 WHERE c.enviado_em IS NULL
                 ORDER BY c.criado_em LIMIT ? FOR UPDATE OF c SKIP LOCKED""", (l, n) -> new Pedido(
                l.getObject("inscricao_id", UUID.class), l.getObject("prova_id", UUID.class), l.getString("nome"),
                l.getString("cidade"), l.getString("data"), l.getInt("distancia_m"), l.getInt("numero_peito"),
                l.getString("nome_cifrado"), l.getString("categoria"), (Integer) l.getObject("tempo_bruto_ms"),
                (Integer) l.getObject("tempo_liquido_ms"), (Integer) l.getObject("posicao_geral"),
                (Integer) l.getObject("posicao_categoria"), chave(l.getObject("prova_id", UUID.class),
                l.getObject("inscricao_id", UUID.class))), LOTE);
        if (lote.isEmpty()) {
            return 0;
        }
        try (ExecutorService envio = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> envios = lote.stream().<Future<?>>map(p -> envio.submit(() -> broker.enviar(
                    "br.largada.resultado.oficializado", "/resultados", p.inscricaoId().toString(),
                    "certificado-" + p.inscricaoId(), p))).toList();
            for (Future<?> enviado : envios) {
                enviado.get();
            }
        } catch (Exception erro) {
            LOG.warn("Broker recusou certificados; nova tentativa em 1 s: {}", erro.getMessage());
            throw new EventoNaoPublicadoException("br.largada.resultado.oficializado", erro);
        }
        jdbc.update("UPDATE certificado_pendente SET enviado_em = now() WHERE inscricao_id = ANY (?)",
                (Object) lote.stream().map(Pedido::inscricaoId).toArray(UUID[]::new));
        return lote.size();
    }

    public static String chave(UUID provaId, UUID inscricaoId) {
        return provaId + "/" + inscricaoId + ".pdf";
    }

    /** A signed address valid for one hour, or nothing while the function did not make the PDF. */
    public java.util.Optional<String> endereco(UUID provaId, UUID inscricaoId) {
        String chave = chave(provaId, inscricaoId);
        if (!armazenamento.existe(BALDE, chave)) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(armazenamento.urlParaLer(BALDE, chave, Duration.ofHours(1)));
    }

    public Map<String, Long> situacao(UUID provaId) {
        return jdbc.queryForMap("""
                SELECT count(*) AS pedidos, count(enviado_em) AS enviados FROM certificado_pendente c
                  JOIN resultado r ON r.inscricao_id = c.inscricao_id WHERE r.prova_id = ?""", provaId)
                .entrySet().stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> ((Number) e.getValue()).longValue()));
    }
}
