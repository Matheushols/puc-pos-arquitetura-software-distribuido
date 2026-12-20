package br.pucminas.balcao.descontos

import br.pucminas.balcao.descontos.elegibilidade.Elegibilidades
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.okJson
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.serverError
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.options
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.PostgreSQLContainer
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

private const val ARTERIS = "7891000100103"
private const val PROTETOR = "7891000100202"

@SpringBootTest
@AutoConfigureMockMvc
class DescontosIT @Autowired constructor(
    private val http: MockMvc,
    private val jdbc: JdbcTemplate,
    private val redis: StringRedisTemplate,
    private val elegibilidades: Elegibilidades,
) {
    private lateinit var cliente: String

    @BeforeEach
    fun clienteNovo() {
        PBM.resetAll()
        PBM.stubFor(
            post("/elegibilidades")
                .willReturn(okJson("""{"descontos":[{"sku":"$ARTERIS","percentual":35}]}""")),
        )
        cliente = cifrar(Random.nextLong(10_000_000_000, 99_999_999_999).toString())
    }

    @Test
    fun `desconto do PBM e depois do cache, sem CPF no banco`() {
        consultar().andExpect {
            jsonPath("$.descontoPendente") { value(false) }
            jsonPath("$.descontos[?(@.sku == '$ARTERIS')].percentual") { value(35) }
            jsonPath("$.descontos[?(@.sku == '$PROTETOR')].percentual") { value(0) }
            jsonPath("$.descontos[0].origem") { value("PBM") }
        }
        consultar().andExpect { jsonPath("$.descontos[0].origem") { value("CACHE") } }
        PBM.verify(1, postRequestedFor(urlEqualTo("/elegibilidades")))
        check(jdbc.queryForList("SELECT cpf_hash FROM elegibilidade", String::class.java).all { it.length == 64 })
    }

    @Test
    fun `sem Redis, a elegibilidade recente vem do PostgreSQL`() {
        consultar()
        redis.delete(redis.keys("elegibilidade:*"))
        consultar().andExpect { jsonPath("$.descontos[0].origem") { value("CACHE") } }
    }

    @Test
    fun `PBM fora responde 200 com desconto pendente`() {
        PBM.stubFor(post("/elegibilidades").willReturn(serverError()))
        consultar().andExpect {
            status { isOk() }
            jsonPath("$.descontoPendente") { value(true) }
            jsonPath("$.descontos.length()") { value(0) }
        }
    }

    @Test
    fun `referência adulterada é recusada`() {
        cliente = cliente.reversed()
        consultar().andExpect { status { isBadRequest() } }
    }

    @Test
    fun `elegibilidade antiga é apagada`() {
        jdbc.update("INSERT INTO elegibilidade VALUES (repeat('a', 64), '1', 10, now() - interval '2 hours')")
        elegibilidades.apagarVencidas()
        check(jdbc.queryForObject("SELECT count(*) FROM elegibilidade WHERE sku = '1'", Int::class.java) == 0)
    }

    private fun consultar(): ResultActionsDsl = http.get("/descontos") {
        param("cliente", cliente)
        param("skus", "$ARTERIS,$PROTETOR")
    }

    companion object {
        private val BANCO = PostgreSQLContainer("postgres:16-alpine")
        private val REDIS = GenericContainer("redis:7.4-alpine").withExposedPorts(6379)
        private val PBM = WireMockServer(options().dynamicPort())

        @JvmStatic
        @DynamicPropertySource
        fun infra(registro: DynamicPropertyRegistry) {
            BANCO.start()
            REDIS.start()
            PBM.start()
            registro.add("spring.datasource.url", BANCO::getJdbcUrl)
            registro.add("spring.datasource.username", BANCO::getUsername)
            registro.add("spring.datasource.password", BANCO::getPassword)
            registro.add("spring.data.redis.host", REDIS::getHost)
            registro.add("spring.data.redis.port", REDIS::getFirstMappedPort)
            registro.add("balcao.pbm.url", PBM::baseUrl)
        }

        /** The same sealing the login of the monolith does. */
        fun cifrar(cpf: String): String {
            val chave = MessageDigest.getInstance("SHA-256").digest("cifra-de-desenvolvimento".toByteArray())
            val iv = Random.nextBytes(12)
            val cifra = Cipher.getInstance("AES/GCM/NoPadding")
            cifra.init(Cipher.ENCRYPT_MODE, SecretKeySpec(chave, "AES"), GCMParameterSpec(128, iv))
            return Base64.getUrlEncoder().withoutPadding().encodeToString(iv + cifra.doFinal(cpf.toByteArray()))
        }
    }
}
