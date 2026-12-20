package br.pucminas.balcao.descontos.elegibilidade

import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.sql.Timestamp
import java.time.Clock
import java.time.Duration

/** What the PBM said in the last 10 minutes: Redis answers first, PostgreSQL when Redis has nothing or is out. */
@Repository
class Elegibilidades(
    private val jdbc: JdbcTemplate,
    private val redis: StringRedisTemplate,
    private val relogio: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun conhecidas(cpfHash: String, skus: Collection<String>): Map<String, BigDecimal> {
        val noRedis = semRedis(emptyMap()) {
            val valores = redis.opsForValue().multiGet(skus.map { chave(cpfHash, it) }).orEmpty()
            skus.zip(valores).mapNotNull { (sku, valor) -> valor?.let { sku to BigDecimal(it) } }.toMap()
        }
        val faltam = skus - noRedis.keys
        return if (faltam.isEmpty()) noRedis else noRedis + noBanco(cpfHash, faltam)
    }

    private fun noBanco(cpfHash: String, skus: Collection<String>): Map<String, BigDecimal> {
        val limite = Timestamp.from(relogio.instant().minus(VALIDADE))
        return jdbc.query(
            "SELECT sku, percentual FROM elegibilidade WHERE cpf_hash = ? AND consultada_em > ? AND sku = ANY (?)",
            { linha, _ -> linha.getString("sku") to linha.getBigDecimal("percentual") },
            cpfHash, limite, skus.toTypedArray(),
        ).toMap()
    }

    fun guardar(cpfHash: String, descontos: Map<String, BigDecimal>) {
        val agora = Timestamp.from(relogio.instant())
        descontos.forEach { (sku, percentual) ->
            jdbc.update(
                """INSERT INTO elegibilidade (cpf_hash, sku, percentual, consultada_em) VALUES (?, ?, ?, ?)
                   ON CONFLICT (cpf_hash, sku) DO UPDATE SET percentual = excluded.percentual,
                                                             consultada_em = excluded.consultada_em""",
                cpfHash, sku, percentual, agora,
            )
        }
        semRedis(Unit) {
            descontos.forEach { (sku, percentual) ->
                redis.opsForValue().set(chave(cpfHash, sku), percentual.toPlainString(), VALIDADE)
            }
        }
    }

    /** Health data is not kept longer than it is useful (section 20). */
    @Scheduled(fixedDelay = 3_600_000)
    fun apagarVencidas() {
        jdbc.update("DELETE FROM elegibilidade WHERE consultada_em < now() - interval '1 hour'")
    }

    private fun <T> semRedis(planoB: T, acao: () -> T): T = try {
        acao()
    } catch (erro: DataAccessException) {
        log.warn("Redis fora: elegibilidade só no PostgreSQL.")
        planoB
    }

    private fun chave(cpfHash: String, sku: String) = "elegibilidade:$cpfHash:$sku"

    private companion object {
        val VALIDADE: Duration = Duration.ofMinutes(10)
    }
}
