package br.pucminas.martelo;

import java.time.Clock;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
class ConfiguracaoDoTempo {

    /** The official clock of the auction (RN09). Milliseconds are what the database, the app and the log all keep. */
    @Bean
    Clock relogio() {
        return Clock.tick(Clock.systemUTC(), Duration.ofMillis(1));
    }

    /** One thread per periodic task: a slow Redis must not delay the hammer. */
    @Bean
    ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler agendador = new ThreadPoolTaskScheduler();
        agendador.setPoolSize(6);
        agendador.setThreadNamePrefix("agenda-");
        return agendador;
    }
}
