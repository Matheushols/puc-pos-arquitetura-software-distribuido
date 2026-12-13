package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.PlantaoProperties;
import br.pucminas.plantao.modelo.cifra.Cifrador;
import br.pucminas.plantao.modelo.entidades.RegrasDeChamada;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.relogio.RelogioSistema;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The plain-Java pieces of the model, wired with the settings of section 20.4. */
@Configuration
class ConfiguracaoModelo {

    @Bean
    OrdenadorFila ordenadorFila() {
        return new OrdenadorFila();
    }

    @Bean
    PoliticaTempoAlvo politicaTempoAlvo(PlantaoProperties propriedades) {
        return new PoliticaTempoAlvo(propriedades.atencaoPercentual());
    }

    @Bean
    CalculadoraIndicadores calculadoraIndicadores() {
        return new CalculadoraIndicadores();
    }

    @Bean
    RegrasDeChamada regrasDeChamada(PlantaoProperties propriedades) {
        return new RegrasDeChamada(propriedades.chamadasMaximas(),
                Duration.ofMinutes(propriedades.intervaloChamadasMinutos()));
    }

    @Bean
    Cifrador cifrador(PlantaoProperties propriedades) {
        return new Cifrador(propriedades.chaveCifraDados());
    }

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService entregaDeEventos() {
        return Executors.newFixedThreadPool(4, Thread.ofPlatform().name("eventos-", 0).daemon().factory());
    }

    @Bean
    BarramentoEventos barramentoEventos(ExecutorService entregaDeEventos) {
        return new BarramentoEventos(entregaDeEventos);
    }

    @Bean(destroyMethod = "close")
    Relogio relogio(PlantaoProperties propriedades) {
        PlantaoProperties.Relogio config = propriedades.relogio();
        String inicio = config == null ? null : config.inicio();
        int aceleracao = config == null ? 1 : config.aceleracao();
        return new RelogioSistema(Clock.systemUTC(), ZoneId.of(propriedades.fuso()),
                StringUtils.hasText(inicio) ? OffsetDateTime.parse(inicio).toInstant() : (Instant) null,
                aceleracao, Duration.ofSeconds(propriedades.tiqueSegundos()));
    }
}
