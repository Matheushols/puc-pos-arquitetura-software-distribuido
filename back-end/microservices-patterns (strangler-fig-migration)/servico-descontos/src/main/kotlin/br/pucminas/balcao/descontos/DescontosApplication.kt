package br.pucminas.balcao.descontos

import br.pucminas.balcao.descontos.pbm.PbmProperties
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.scheduling.annotation.EnableScheduling
import java.time.Clock

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(PbmProperties::class)
class DescontosApplication {

    @Bean
    fun relogio(): Clock = Clock.systemUTC()
}

fun main(args: Array<String>) {
    runApplication<DescontosApplication>(*args)
}
