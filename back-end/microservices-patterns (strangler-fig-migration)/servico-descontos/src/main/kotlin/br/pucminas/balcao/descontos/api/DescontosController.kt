package br.pucminas.balcao.descontos.api

import br.pucminas.balcao.descontos.elegibilidade.Consulta
import br.pucminas.balcao.descontos.elegibilidade.Descontos
import br.pucminas.balcao.descontos.elegibilidade.ReferenciaInvalida
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI

/**
 * Called by the BFF, when the order is made, and by Pagamentos, when it is picked up. The encrypted reference is the
 * credential: only the login issues it, and it works days later, when there is no customer token any more.
 */
@RestController
class DescontosController(private val descontos: Descontos) {

    @GetMapping("/descontos")
    fun consultar(
        @RequestParam cliente: String,
        @RequestParam @NotEmpty @Size(max = 50) skus: List<String>,
    ): Consulta = descontos.consultar(cliente, skus.distinct())

    @ExceptionHandler(ReferenciaInvalida::class)
    fun referenciaInvalida(erro: ReferenciaInvalida): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, erro.message).apply {
            type = URI.create("/problemas/referencia-invalida")
        }
}
