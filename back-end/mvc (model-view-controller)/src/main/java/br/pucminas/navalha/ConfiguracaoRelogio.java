package br.pucminas.navalha;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Every rule reads "now" from this clock. With {@code navalha.relogio.inicio} set, the clock starts at that instant
 * and keeps ticking, which lets the sample data of section 16 be tested on any real date.
 */
@Configuration
class ConfiguracaoRelogio {

    @Bean
    Clock relogio(NavalhaProperties propriedades) {
        Clock sistema = Clock.systemUTC();
        String inicio = propriedades.relogio() == null ? null : propriedades.relogio().inicio();
        if (!StringUtils.hasText(inicio)) {
            return sistema;
        }
        Duration deslocamento = Duration.between(sistema.instant(), OffsetDateTime.parse(inicio).toInstant());
        return Clock.offset(sistema, deslocamento);
    }
}
