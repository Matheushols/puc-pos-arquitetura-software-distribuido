package br.pucminas.garagem.precos.fipe;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import br.pucminas.garagem.precos.PropriedadesPrecos;

/** RN06: values kept for 24 hours, by model and month. Reads are one MGET. Without Redis it is just an empty cache. */
@Component
class CacheFipe {

    private static final Logger LOG = LoggerFactory.getLogger(CacheFipe.class);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final StringRedisTemplate redis;
    private final Clock relogio;
    private final Duration validade;

    CacheFipe(StringRedisTemplate redis, Clock relogio, PropriedadesPrecos propriedades) {
        this.redis = redis;
        this.relogio = relogio;
        this.validade = propriedades.fipe().validadeDoCache();
    }

    Map<ModeloFipe, ValorFipe> buscar(List<ModeloFipe> modelos) {
        try {
            List<String> guardados = redis.opsForValue().multiGet(modelos.stream().map(this::chave).toList());
            Map<ModeloFipe, ValorFipe> encontrados = new HashMap<>();
            for (int i = 0; i < modelos.size(); i++) {
                if (guardados.get(i) != null) {
                    encontrados.put(modelos.get(i), ler(guardados.get(i)));
                }
            }
            return encontrados;
        } catch (DataAccessException e) {
            LOG.warn("cache FIPE indisponível na leitura: {}", e.getMessage());
            return Map.of();
        }
    }

    /** A single round trip with one SETEX per model. */
    void guardar(Map<ModeloFipe, ValorFipe> valores) {
        if (valores.isEmpty()) {
            return;
        }
        try {
            redis.executePipelined((RedisCallback<Object>) conexao -> {
                valores.forEach((modelo, valor) -> conexao.stringCommands()
                        .setEx(bytes(chave(modelo)), validade.toSeconds(), bytes(escrever(valor))));
                return null;
            });
        } catch (DataAccessException e) {
            LOG.warn("cache FIPE indisponível na escrita: {}", e.getMessage());
        }
    }

    String chave(ModeloFipe modelo) {
        return "garagem:fipe:" + YearMonth.now(relogio.withZone(FUSO)) + ":" + modelo.codigo() + ":" + modelo.ano();
    }

    private static String escrever(ValorFipe valor) {
        return valor.valor().toPlainString() + ";" + valor.mesReferencia();
    }

    private static ValorFipe ler(String texto) {
        String[] partes = texto.split(";", 2);
        return new ValorFipe(new BigDecimal(partes[0]), partes[1]);
    }

    private static byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }
}
