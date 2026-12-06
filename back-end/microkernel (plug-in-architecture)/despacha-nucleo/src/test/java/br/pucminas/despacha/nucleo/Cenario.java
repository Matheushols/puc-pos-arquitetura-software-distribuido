package br.pucminas.despacha.nucleo;

import br.pucminas.despacha.nucleo.cep.ResolvedorCep;
import br.pucminas.despacha.nucleo.cotacao.ParametrosCotacao;
import br.pucminas.despacha.nucleo.cotacao.ServicoCotacao;
import br.pucminas.despacha.nucleo.cotacao.SolicitacaoCotacao;
import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import br.pucminas.despacha.nucleo.envio.ServicoEnvio;
import br.pucminas.despacha.nucleo.loja.ServicoLojas;
import br.pucminas.despacha.nucleo.plugins.Disjuntor;
import br.pucminas.despacha.nucleo.plugins.ExecutorPlugins;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import br.pucminas.despacha.spi.PluginTransportadora;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** The whole core wired with fake plugins and in-memory ports: a store in Belo Horizonte with every plugin on. */
public class Cenario implements AutoCloseable {

    public final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-06T14:30:00Z"));
    public final RepositoriosEmMemoria repositorios = new RepositoriosEmMemoria();
    public final RegistroPlugins registro;
    public final ExecutorPlugins executor = new ExecutorPlugins(Duration.ofSeconds(2));
    public final ResolvedorCep resolvedor = new ResolvedorCep(repositorios.ceps);
    public final ServicoCotacao cotacoes;
    public final ServicoEnvio envios;
    public final ServicoLojas lojas;
    public final long lojaId;

    public Cenario(PluginTransportadora... plugins) {
        registro = new RegistroPlugins(List.of(plugins), 1, () -> new Disjuntor(5, Duration.ofSeconds(60), relogio),
                repositorios.ativos);
        cotacoes = new ServicoCotacao(repositorios.lojas, repositorios.regras, repositorios.cotacoes, registro, executor,
                resolvedor, ParametrosCotacao.padrao(), relogio);
        envios = new ServicoEnvio(repositorios.cotacoes, repositorios.envios, repositorios.ativos, registro, executor,
                relogio);
        lojas = new ServicoLojas(repositorios.lojas, repositorios.ativos, repositorios.regras, registro, resolvedor, relogio);
        lojaId = repositorios.lojas.salvar(new Loja(null, "Flor de Ipê", "12345678000199", "30130000")).id();
        for (PluginTransportadora plugin : plugins) {
            repositorios.ativos.salvar(new PluginAtivo(null, lojaId, plugin.descrever().id(), true,
                    Map.of("token", "x"), relogio.instant()));
        }
    }

    public Cenario comFreteGratis(String minimo, ModalidadeGratis modalidade) {
        repositorios.regras.salvar(lojaId, new RegraFreteGratis(new BigDecimal(minimo), modalidade, true));
        return this;
    }

    /** Section 15.2: gift kit to Salvador. */
    public static SolicitacaoCotacao kitParaSalvador() {
        return new SolicitacaoCotacao("40140110", new BigDecimal("249.90"), 30, 20, 15, new BigDecimal("1.80"));
    }

    @Override
    public void close() {
        executor.close();
    }
}
