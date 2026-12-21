package br.pucminas.largada.fotos;

import br.pucminas.largada.plataforma.eventos.Broker;
import br.pucminas.largada.plataforma.objetos.Armazenamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** RF09. The photographer sends the files straight to the storage; this service signs, records and announces. */
@Service
public class Fotos {

    public static final String BALDE = "fotos";
    public static final String TIPO = "image/jpeg";
    private static final Logger LOG = LoggerFactory.getLogger(Fotos.class);
    private static final Duration VALIDADE_DO_ENVIO = Duration.ofHours(1);
    private static final Duration VALIDADE_DA_LEITURA = Duration.ofHours(1);
    private static final int LOTE = 200;

    private final JdbcTemplate jdbc;
    private final Armazenamento armazenamento;
    private final Broker broker;
    private final TransactionTemplate transacao;

    Fotos(JdbcTemplate jdbc, Armazenamento armazenamento, Broker broker, TransactionTemplate transacao) {
        this.jdbc = jdbc;
        this.armazenamento = armazenamento;
        this.broker = broker;
        this.transacao = transacao;
    }

    @EventListener(ApplicationReadyEvent.class)
    void prepararBalde() {
        armazenamento.garantirBalde(BALDE);
    }

    public record Envio(UUID id, String url) {
    }

    /** One signed PUT address per photo. The file never passes through the service. */
    public List<Envio> abrirLote(UUID provaId, int quantidade) {
        List<Envio> envios = new ArrayList<>(quantidade);
        List<Object[]> linhas = new ArrayList<>(quantidade);
        for (int i = 0; i < quantidade; i++) {
            UUID id = UUID.randomUUID();
            String chave = provaId + "/" + id + ".jpg";
            linhas.add(new Object[]{id, provaId, chave});
            envios.add(new Envio(id, armazenamento.urlParaEnviar(BALDE, chave, TIPO, VALIDADE_DO_ENVIO)));
        }
        jdbc.batchUpdate("INSERT INTO foto (id, prova_id, chave_s3, status) VALUES (?, ?, ?, 'AGUARDANDO_ENVIO')", linhas);
        return envios;
    }

    /** @return how many photos were found in the storage and will be read */
    public int confirmar(List<UUID> ids) {
        List<Map<String, Object>> aguardando = jdbc.queryForList(
                "SELECT id, chave_s3 FROM foto WHERE id = ANY (?) AND status = 'AGUARDANDO_ENVIO'",
                (Object) ids.toArray(UUID[]::new));
        List<UUID> recebidas = aguardando.stream()
                .filter(f -> armazenamento.existe(BALDE, (String) f.get("chave_s3")))
                .map(f -> (UUID) f.get("id")).toList();
        jdbc.update("UPDATE foto SET status = 'RECEBIDA', recebida_em = now() WHERE id = ANY (?)",
                (Object) recebidas.toArray(UUID[]::new));
        return recebidas.size();
    }

    record FotoRecebida(UUID fotoId, UUID provaId, String chave) {
    }

    /** CloudEvent br.largada.foto.recebida, one per photo, so the function scales with the photos (section 18.6). */
    @Scheduled(fixedDelay = 500)
    void anunciarRecebidas() {
        Integer anunciadas;
        do {
            anunciadas = transacao.execute(estado -> anunciarLote());
        } while (anunciadas != null && anunciadas == LOTE);
    }

    private int anunciarLote() {
        List<FotoRecebida> lote = jdbc.query("""
                SELECT id, prova_id, chave_s3 FROM foto WHERE status = 'RECEBIDA' AND evento_em IS NULL
                 ORDER BY recebida_em LIMIT ? FOR UPDATE SKIP LOCKED""", (l, n) -> new FotoRecebida(
                l.getObject("id", UUID.class), l.getObject("prova_id", UUID.class), l.getString("chave_s3")), LOTE);
        if (lote.isEmpty()) {
            return 0;
        }
        try (ExecutorService envio = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> envios = lote.stream().<Future<?>>map(f -> envio.submit(() -> broker.enviar("br.largada.foto.recebida",
                    "/fotos", f.fotoId().toString(), "foto-" + f.fotoId(), f))).toList();
            for (Future<?> enviado : envios) {
                enviado.get();
            }
        } catch (Exception erro) {
            LOG.warn("Broker recusou fotos; nova tentativa em seguida: {}", erro.getMessage());
            throw new IllegalStateException(erro);
        }
        jdbc.update("UPDATE foto SET evento_em = now() WHERE id = ANY (?)",
                (Object) lote.stream().map(FotoRecebida::fotoId).toArray(UUID[]::new));
        return lote.size();
    }

    public record Encontrada(UUID id, String url) {
    }

    /** RN10: the photos where the number appears, with addresses that expire. */
    public List<Encontrada> doNumero(UUID provaId, int numero) {
        return jdbc.query("""
                SELECT f.id, f.chave_s3 FROM foto f JOIN foto_numero n ON n.foto_id = f.id
                 WHERE f.prova_id = ? AND n.numero_peito = ? AND f.status = 'PROCESSADA'
                 ORDER BY f.recebida_em LIMIT 200""", (l, n) -> new Encontrada(l.getObject("id", UUID.class),
                armazenamento.urlParaLer(BALDE, l.getString("chave_s3"), VALIDADE_DA_LEITURA)), provaId, numero);
    }

    /** Section 20: a removal asked by a runner, through the organizer. The file goes too. */
    public boolean remover(UUID id) {
        List<String> chaves = jdbc.queryForList("SELECT chave_s3 FROM foto WHERE id = ? AND status <> 'REMOVIDA'", String.class, id);
        if (chaves.isEmpty()) {
            return false;
        }
        armazenamento.apagar(BALDE, chaves.getFirst());
        jdbc.update("DELETE FROM foto_numero WHERE foto_id = ?", id);
        jdbc.update("UPDATE foto SET status = 'REMOVIDA' WHERE id = ?", id);
        return true;
    }

    /** Section 19: three failures of the function, and the photo waits for a person. */
    public void marcarParaRevisao(UUID id) {
        jdbc.update("UPDATE foto SET status = 'PENDENTE_REVISAO' WHERE id = ? AND status = 'RECEBIDA'", id);
    }

    public Map<String, Object> situacao(UUID provaId) {
        return jdbc.queryForMap("""
                SELECT count(*) FILTER (WHERE status = 'RECEBIDA') AS recebidas,
                       count(*) FILTER (WHERE status = 'PROCESSADA') AS processadas,
                       count(*) FILTER (WHERE status = 'PENDENTE_REVISAO') AS pendentes_revisao,
                       min(recebida_em) AS primeira, max(processada_em) AS ultima
                  FROM foto WHERE prova_id = ?""", provaId);
    }
}
