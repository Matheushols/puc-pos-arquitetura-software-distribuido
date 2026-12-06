package br.pucminas.despacha.app.config;

import br.pucminas.despacha.nucleo.cep.ResolvedorCep;
import br.pucminas.despacha.nucleo.cep.TabelaCep;
import br.pucminas.despacha.nucleo.cotacao.ServicoCotacao;
import br.pucminas.despacha.nucleo.dominio.CotacaoRepositorio;
import br.pucminas.despacha.nucleo.dominio.EnvioRepositorio;
import br.pucminas.despacha.nucleo.dominio.LojaRepositorio;
import br.pucminas.despacha.nucleo.dominio.PluginAtivoRepositorio;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratisRepositorio;
import br.pucminas.despacha.nucleo.envio.ServicoEnvio;
import br.pucminas.despacha.nucleo.loja.ServicoLojas;
import br.pucminas.despacha.nucleo.plugins.Disjuntor;
import br.pucminas.despacha.nucleo.plugins.ExecutorPlugins;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

/**
 * Wires the plain-Java core as beans. The core never sees Spring: everything it needs
 * (ports, parameters, clock) comes in through constructors.
 */
@Configuration
@EnableConfigurationProperties(DespachaProperties.class)
public class ConfiguracaoNucleo {

    /** Tracking codes and labels use the Brazilian calendar date. */
    @Bean
    Clock relogio() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }

    /** Built once at startup from every plugin JAR on the classpath (section 7.3). */
    @Bean
    RegistroPlugins registroPlugins(DespachaProperties propriedades, @Lazy PluginAtivoRepositorio pluginsAtivos,
                                    Clock relogio) {
        var disjuntor = propriedades.plugins().disjuntor();
        return new RegistroPlugins(RegistroPlugins.descobrir(getClass().getClassLoader()),
                propriedades.contrato().versaoMaiorAceita(),
                () -> new Disjuntor(disjuntor.falhasParaAbrir(), Duration.ofSeconds(disjuntor.segundosAberto()), relogio),
                pluginsAtivos);
    }

    @Bean(destroyMethod = "close")
    ExecutorPlugins executorPlugins(DespachaProperties propriedades) {
        return new ExecutorPlugins(Duration.ofMillis(propriedades.plugins().tempoLimiteMs()));
    }

    @Bean
    ResolvedorCep resolvedorCep(TabelaCep tabela) {
        return new ResolvedorCep(tabela);
    }

    @Bean
    ServicoCotacao servicoCotacao(LojaRepositorio lojas, RegraFreteGratisRepositorio regras, CotacaoRepositorio cotacoes,
                                  RegistroPlugins registro, ExecutorPlugins executor, ResolvedorCep resolvedor,
                                  DespachaProperties propriedades, Clock relogio) {
        return new ServicoCotacao(lojas, regras, cotacoes, registro, executor, resolvedor,
                propriedades.cotacao().parametros(), relogio);
    }

    @Bean
    ServicoEnvio servicoEnvio(CotacaoRepositorio cotacoes, EnvioRepositorio envios, PluginAtivoRepositorio pluginsAtivos,
                              RegistroPlugins registro, ExecutorPlugins executor, Clock relogio) {
        return new ServicoEnvio(cotacoes, envios, pluginsAtivos, registro, executor, relogio);
    }

    @Bean
    ServicoLojas servicoLojas(LojaRepositorio lojas, PluginAtivoRepositorio pluginsAtivos,
                              RegraFreteGratisRepositorio regras, RegistroPlugins registro, ResolvedorCep resolvedor,
                              Clock relogio) {
        return new ServicoLojas(lojas, pluginsAtivos, regras, registro, resolvedor, relogio);
    }
}
