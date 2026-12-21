package br.pucminas.largada.numeronafoto;

import br.pucminas.largada.numeronafoto.ocr.Jpeg;
import br.pucminas.largada.numeronafoto.ocr.LeitorDeNumeros;
import br.pucminas.largada.plataforma.objetos.Armazenamento;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * RF09: one CloudEvent br.largada.foto.recebida, one photo. Any error answers 500, and the trigger tries again
 * three times before the dead letter (section 19). Processing a photo twice changes nothing.
 */
@RestController
class LeituraDaFoto {

    private static final Logger LOG = LoggerFactory.getLogger(LeituraDaFoto.class);
    private static final String BALDE = "fotos";

    private final Armazenamento armazenamento;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;
    private final Timer duracao;

    LeituraDaFoto(Armazenamento armazenamento, JdbcTemplate jdbc, TransactionTemplate transacao, MeterRegistry metricas) {
        this.armazenamento = armazenamento;
        this.jdbc = jdbc;
        this.transacao = transacao;
        this.duracao = Timer.builder("largada.foto.leitura").publishPercentileHistogram().register(metricas);
    }

    record FotoRecebida(UUID fotoId, UUID provaId, String chave) {
    }

    @PostMapping("/")
    ResponseEntity<Void> receber(@RequestBody FotoRecebida foto) {
        List<String> status = jdbc.queryForList("SELECT status FROM foto WHERE id = ?", String.class, foto.fotoId());
        if (status.isEmpty() || !"RECEBIDA".equals(status.getFirst())) {
            // Already read, removed by the organizer, or unknown: nothing to do, and nothing to retry.
            return ResponseEntity.accepted().build();
        }
        List<LeitorDeNumeros.NumeroLido> numeros = duracao.record(() ->
                LeitorDeNumeros.ler(Jpeg.ler(armazenamento.ler(BALDE, foto.chave()))));
        transacao.executeWithoutResult(estado -> registrar(foto.fotoId(), numeros));
        LOG.info("Foto {}: numeros {}", foto.fotoId(), numeros.stream().map(LeitorDeNumeros.NumeroLido::numero).toList());
        return ResponseEntity.accepted().build();
    }

    private void registrar(UUID fotoId, List<LeitorDeNumeros.NumeroLido> numeros) {
        jdbc.batchUpdate("INSERT INTO foto_numero (foto_id, numero_peito, confianca) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                numeros.stream().map(n -> new Object[]{fotoId, n.numero(), (float) n.confianca()}).toList());
        jdbc.update("UPDATE foto SET status = 'PROCESSADA', processada_em = now() WHERE id = ? AND status = 'RECEBIDA'", fotoId);
    }
}
