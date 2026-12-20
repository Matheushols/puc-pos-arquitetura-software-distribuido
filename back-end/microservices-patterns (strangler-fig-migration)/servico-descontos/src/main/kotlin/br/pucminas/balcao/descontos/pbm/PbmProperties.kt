package br.pucminas.balcao.descontos.pbm

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("balcao.pbm")
data class PbmProperties(
    val url: String,
    val tempoLimite: Duration = Duration.ofSeconds(2),
    val chamadasSimultaneas: Int = 20,
    val esperaDaNovaTentativa: Duration = Duration.ofMillis(200),
    val janela: Int = 20,
    val percentualDeFalhas: Float = 50f,
    val tempoAberto: Duration = Duration.ofSeconds(30),
    val chamadasDeTeste: Int = 5,
)
