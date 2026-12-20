package br.pucminas.balcao.descontos.elegibilidade

import br.pucminas.balcao.descontos.pbm.PbmProtegido
import br.pucminas.balcao.descontos.pbm.RespostaDoPbm
import org.springframework.stereotype.Service
import java.math.BigDecimal

enum class Origem { PBM, CACHE }

data class Desconto(val sku: String, val percentual: BigDecimal, val origem: Origem)

/** With {@code descontoPendente}, the products that are missing were not answered by the PBM (RN12). */
data class Consulta(val descontos: List<Desconto>, val descontoPendente: Boolean)

/** RF05. The PBM being out is a normal answer here, never an error for the customer. */
@Service
class Descontos(
    private val protecao: ProtecaoDoCpf,
    private val elegibilidades: Elegibilidades,
    private val pbm: PbmProtegido,
) {
    fun consultar(referencia: String, skus: Collection<String>): Consulta {
        val cpf = protecao.abrir(referencia)
        val hash = protecao.hash(cpf)
        val conhecidos = elegibilidades.conhecidas(hash, skus)
        val doCache = conhecidos.map { (sku, percentual) -> Desconto(sku, percentual, Origem.CACHE) }
        val faltam = skus - conhecidos.keys
        if (faltam.isEmpty()) return Consulta(doCache, descontoPendente = false)

        return when (val resposta = pbm.consultar(cpf, faltam)) {
            is RespostaDoPbm.Indisponivel -> Consulta(doCache, descontoPendente = true)
            is RespostaDoPbm.Descontos -> {
                elegibilidades.guardar(hash, resposta.porSku)
                val doPbm = resposta.porSku.map { (sku, percentual) -> Desconto(sku, percentual, Origem.PBM) }
                Consulta(doCache + doPbm, descontoPendente = false)
            }
        }
    }
}
