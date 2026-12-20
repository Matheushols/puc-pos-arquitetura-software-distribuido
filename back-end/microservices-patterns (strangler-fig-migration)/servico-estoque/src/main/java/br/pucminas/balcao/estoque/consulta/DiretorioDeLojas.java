package br.pucminas.balcao.estoque.consulta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The read copy of the stores (section 10.2). Lojas owns them; the copy in the database lets Estoque start and
 * answer while Lojas is out.
 */
@Component
public class DiretorioDeLojas {

    private static final Logger LOG = LoggerFactory.getLogger(DiretorioDeLojas.class);
    private static final Duration ENTRE_COPIAS = Duration.ofMinutes(10);

    private final JdbcTemplate jdbc;
    private final RestClient lojas;
    private Instant ultimaCopia = Instant.EPOCH;
    private volatile Map<Integer, Loja> conhecidas = Map.of();

    DiretorioDeLojas(JdbcTemplate jdbc, @Value("${balcao.lojas-url}") String url) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(2));
        this.jdbc = jdbc;
        this.lojas = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
        ler();
    }

    public record Loja(int id, String nome, double latitude, double longitude) {
    }

    Map<Integer, Loja> todas() {
        return conhecidas;
    }

    @Scheduled(fixedDelay = 5_000)
    void copiar() {
        if (Instant.now().isBefore(ultimaCopia.plus(ENTRE_COPIAS))) {
            return;
        }
        try {
            gravar(lojas.get().uri("/api/lojas").retrieve().body(new ParameterizedTypeReference<>() { }));
            ultimaCopia = Instant.now();
        } catch (RestClientException erro) {
            LOG.info("Lojas ainda não respondeu: {} lojas na cópia local.", conhecidas.size());
        }
    }

    public void gravar(List<Loja> recebidas) {
        recebidas.forEach(loja -> jdbc.update("""
                INSERT INTO loja (id, nome, latitude, longitude) VALUES (?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET nome = excluded.nome, latitude = excluded.latitude,
                                               longitude = excluded.longitude""",
                loja.id(), loja.nome(), loja.latitude(), loja.longitude()));
        ler();
    }

    private void ler() {
        conhecidas = jdbc.query("SELECT * FROM loja", (linha, n) -> new Loja(linha.getInt("id"),
                        linha.getString("nome"), linha.getDouble("latitude"), linha.getDouble("longitude")))
                .stream().collect(Collectors.toMap(Loja::id, Function.identity()));
    }
}
