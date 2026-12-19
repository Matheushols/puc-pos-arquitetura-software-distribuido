package br.pucminas.garagem.anuncios.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

import br.pucminas.garagem.anuncios.TesteDeAnuncios;

class PublicadorOutboxIT extends TesteDeAnuncios {

    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private JdbcClient jdbc;

    @Test
    void eventosChegamEmOrdemEVoltamSeOStreamSumir() {
        long gravados = jdbc.sql("SELECT count(*) FROM outbox").query(Long.class).single();
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(ids()).hasSizeGreaterThanOrEqualTo((int) gravados));
        assertThat(ids()).isSorted();

        redis.delete(PublicadorOutbox.STREAM);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(ids()).hasSizeGreaterThanOrEqualTo((int) gravados));
        assertThat(ids()).isSorted();
    }

    private List<Long> ids() {
        List<MapRecord<String, Object, Object>> registros =
                redis.opsForStream().range(PublicadorOutbox.STREAM, Range.unbounded());
        return registros.stream().map(registro -> Long.valueOf((String) registro.getValue().get("eventoId"))).toList();
    }
}
