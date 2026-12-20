package br.pucminas.balcao.descontos.pbm

import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.math.BigDecimal
import java.net.http.HttpClient

class RespostaInvalidaDoPbm(mensagem: String) : RuntimeException(mensagem)

/** The raw call to the laboratories' PBM. The CPF goes in the body, so no access log or trace keeps it. */
@Component
class ClienteDoPbm(propriedades: PbmProperties) {

    private val http = RestClient.builder()
        .baseUrl(propriedades.url)
        .requestFactory(
            JdkClientHttpRequestFactory(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(propriedades.tempoLimite).build(),
            ).apply { setReadTimeout(propriedades.tempoLimite) },
        ).build()

    private data class Pedido(val cpf: String, val skus: Collection<String>)

    data class Desconto(val sku: String, val percentual: BigDecimal)

    data class Resposta(val descontos: List<Desconto>)

    /** The discount of each product. A product out of the programs has none (RN11). */
    fun consultar(cpf: String, skus: Collection<String>): Map<String, BigDecimal> {
        val resposta = http.post().uri("/elegibilidades").body(Pedido(cpf, skus)).retrieve().body<Resposta>()
            ?: throw RespostaInvalidaDoPbm("PBM respondeu sem corpo.")
        val concedidos = resposta.descontos.associate { it.sku to validado(it.percentual) }
        return skus.associateWith { concedidos[it] ?: BigDecimal.ZERO }
    }

    /** Section 20, API10: a discount of 100% is a bug of the PBM, not a gift. */
    private fun validado(percentual: BigDecimal): BigDecimal =
        if (percentual in BigDecimal.ZERO..MAXIMO) percentual
        else throw RespostaInvalidaDoPbm("Percentual fora do intervalo: $percentual")

    private companion object {
        val MAXIMO: BigDecimal = BigDecimal(90)
    }
}
