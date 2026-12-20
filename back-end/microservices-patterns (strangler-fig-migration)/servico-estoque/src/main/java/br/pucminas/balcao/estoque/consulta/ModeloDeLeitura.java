package br.pucminas.balcao.estoque.consulta;

import br.pucminas.balcao.estoque.comandos.SaldoMudou;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The query side of section 7.4: one hash per product in Redis, with the quantity each store offers. Every write
 * carries the version of the balance, so two updates that cross on the way never leave the older one. Redis is not
 * the source of truth: a missing key is built again from PostgreSQL.
 */
@Component
public class ModeloDeLeitura {

    private static final Logger LOG = LoggerFactory.getLogger(ModeloDeLeitura.class);
    private static final String COMPLETO = "completo";
    private static final long VALIDADE_S = 3_600;
    private static final RedisScript<Long> GRAVAR_SE_MAIS_NOVO = new DefaultRedisScript<>("""
            for i = 2, #ARGV, 3 do
              local atual = redis.call('HGET', KEYS[1], ARGV[i])
              local versao = atual and tonumber(string.match(atual, '^(%d+):')) or -1
              if tonumber(ARGV[i + 1]) > versao then
                redis.call('HSET', KEYS[1], ARGV[i], ARGV[i + 1] .. ':' .. ARGV[i + 2])
              end
            end
            if ARGV[1] ~= '0' then
              redis.call('HSET', KEYS[1], 'completo', '1')
              redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final JdbcTemplate jdbc;

    ModeloDeLeitura(StringRedisTemplate redis, JdbcTemplate jdbc) {
        this.redis = redis;
        this.jdbc = jdbc;
    }

    record Disponivel(int lojaId, int quantidade) {
    }

    @TransactionalEventListener
    public void saldoMudou(SaldoMudou mudanca) {
        try {
            gravar(mudanca.sku(), List.of(mudanca), 0);
        } catch (DataAccessException erro) {
            LOG.warn("Redis fora: a disponibilidade de {} será corrigida pela conferência.", mudanca.sku());
        }
    }

    /** Covers the updates that Redis missed while it was out. */
    @Scheduled(fixedDelay = 30_000)
    void conferir() {
        try {
            saldos("atualizado_em > now() - interval '2 minutes'")
                    .forEach(saldo -> gravar(saldo.sku(), List.of(saldo), 0));
        } catch (DataAccessException erro) {
            LOG.debug("Conferência adiada: Redis fora.");
        }
    }

    List<Disponivel> doProduto(String sku) {
        try {
            Map<Object, Object> campos = redis.opsForHash().entries(chave(sku));
            if (campos.containsKey(COMPLETO)) {
                return campos.entrySet().stream().filter(campo -> !COMPLETO.equals(campo.getKey()))
                        .map(campo -> new Disponivel(Integer.parseInt((String) campo.getKey()), quantidade(campo.getValue())))
                        .toList();
            }
        } catch (DataAccessException erro) {
            LOG.warn("Redis fora: disponibilidade lida do PostgreSQL.");
            return disponiveis(doBanco(sku));
        }
        return disponiveis(reconstruir(sku));
    }

    private List<SaldoMudou> reconstruir(String sku) {
        List<SaldoMudou> saldos = doBanco(sku);
        if (!saldos.isEmpty()) {
            gravar(sku, saldos, VALIDADE_S);
        }
        return saldos;
    }

    private void gravar(String sku, Collection<SaldoMudou> saldos, long validade) {
        List<String> argumentos = new ArrayList<>(List.of(Long.toString(validade)));
        for (SaldoMudou saldo : saldos) {
            argumentos.addAll(List.of("" + saldo.lojaId(), "" + saldo.versao(), "" + saldo.disponivel()));
        }
        redis.execute(GRAVAR_SE_MAIS_NOVO, List.of(chave(sku)), argumentos.toArray());
    }

    private List<SaldoMudou> doBanco(String sku) {
        return saldos("sku = ?", sku);
    }

    private List<SaldoMudou> saldos(String condicao, Object... parametros) {
        return jdbc.query("""
                SELECT sku, loja_id, versao, greatest(0, fisico - reservado_app - reservado_legado - seguranca) AS disponivel
                  FROM saldo_loja WHERE\s""" + condicao, (linha, n) -> new SaldoMudou(linha.getString("sku"),
                linha.getInt("loja_id"), linha.getInt("disponivel"), linha.getLong("versao")), parametros);
    }

    private static List<Disponivel> disponiveis(List<SaldoMudou> saldos) {
        return saldos.stream().map(saldo -> new Disponivel(saldo.lojaId(), saldo.disponivel())).toList();
    }

    private static int quantidade(Object campo) {
        String valor = (String) campo;
        return Integer.parseInt(valor.substring(valor.indexOf(':') + 1));
    }

    private static String chave(String sku) {
        return "disponibilidade:" + sku;
    }
}
