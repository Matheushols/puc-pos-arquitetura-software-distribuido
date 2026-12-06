package br.pucminas.despacha.nucleo.loja;

import br.pucminas.despacha.nucleo.cep.ResolvedorCep;
import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.LojaRepositorio;
import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.dominio.PluginAtivoRepositorio;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratisRepositorio;
import br.pucminas.despacha.nucleo.erros.ConfiguracaoDePluginInvalidaException;
import br.pucminas.despacha.nucleo.erros.LojaJaCadastradaException;
import br.pucminas.despacha.nucleo.erros.RecursoNaoEncontradoException;
import br.pucminas.despacha.nucleo.plugins.PluginCarregado;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import br.pucminas.despacha.spi.ConfiguracaoInvalidaException;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;

/** Stores, the plugins each one switches on and its free-shipping rule (RF01, RF03 to RF05). */
public class ServicoLojas {

    private final LojaRepositorio lojas;
    private final PluginAtivoRepositorio pluginsAtivos;
    private final RegraFreteGratisRepositorio regras;
    private final RegistroPlugins registro;
    private final ResolvedorCep resolvedor;
    private final Clock relogio;

    public ServicoLojas(LojaRepositorio lojas, PluginAtivoRepositorio pluginsAtivos, RegraFreteGratisRepositorio regras,
                        RegistroPlugins registro, ResolvedorCep resolvedor, Clock relogio) {
        this.lojas = lojas;
        this.pluginsAtivos = pluginsAtivos;
        this.regras = regras;
        this.registro = registro;
        this.resolvedor = resolvedor;
        this.relogio = relogio;
    }

    /** The origin ZIP code must be resolvable, or no quote could ever be made for the store. */
    public Loja cadastrar(String nome, String cnpj, String cepOrigem) {
        String cep = resolvedor.resolver(cepOrigem).cep();
        if (lojas.existeCnpj(cnpj)) {
            throw new LojaJaCadastradaException("Já existe uma loja com o CNPJ %s.".formatted(cnpj));
        }
        return lojas.salvar(new Loja(null, nome.strip(), cnpj, cep));
    }

    public Loja buscar(long lojaId) {
        return lojas.buscar(lojaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Loja %d não encontrada.".formatted(lojaId)));
    }

    /** RN19: the plugin itself validates the configuration before it is stored. */
    public PluginAtivo ativarPlugin(long lojaId, String pluginId, Map<String, String> configuracao) {
        buscar(lojaId);
        PluginCarregado plugin = registro.exigir(pluginId);
        try {
            plugin.plugin().validarConfiguracao(Map.copyOf(configuracao));
        } catch (ConfiguracaoInvalidaException recusa) {
            throw new ConfiguracaoDePluginInvalidaException("%s: %s".formatted(plugin.nome(), recusa.getMessage()));
        }
        Long id = pluginsAtivos.buscar(lojaId, pluginId).map(PluginAtivo::id).orElse(null);
        return pluginsAtivos.salvar(new PluginAtivo(id, lojaId, pluginId, true, configuracao, relogio.instant()));
    }

    /** Idempotent: switching off a plugin that was never on changes nothing. */
    public void desativarPlugin(long lojaId, String pluginId) {
        buscar(lojaId);
        registro.exigir(pluginId);
        pluginsAtivos.buscar(lojaId, pluginId)
                .filter(PluginAtivo::ativo)
                .ifPresent(ativo -> pluginsAtivos.salvar(ativo.desativado()));
    }

    public RegraFreteGratis definirRegraFreteGratis(long lojaId, BigDecimal valorMinimo, ModalidadeGratis modalidade) {
        buscar(lojaId);
        return regras.salvar(lojaId, new RegraFreteGratis(valorMinimo, modalidade, true));
    }

    public Optional<RegraFreteGratis> regraFreteGratis(long lojaId) {
        buscar(lojaId);
        return regras.daLoja(lojaId);
    }
}
