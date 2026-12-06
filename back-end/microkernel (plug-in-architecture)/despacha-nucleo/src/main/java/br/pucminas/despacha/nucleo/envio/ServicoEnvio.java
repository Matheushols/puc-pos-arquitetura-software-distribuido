package br.pucminas.despacha.nucleo.envio;

import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.CotacaoRepositorio;
import br.pucminas.despacha.nucleo.dominio.Envio;
import br.pucminas.despacha.nucleo.dominio.EnvioRepositorio;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.dominio.PluginAtivoRepositorio;
import br.pucminas.despacha.nucleo.dominio.StatusEnvio;
import br.pucminas.despacha.nucleo.erros.CotacaoExpiradaException;
import br.pucminas.despacha.nucleo.erros.CotacaoJaUtilizadaException;
import br.pucminas.despacha.nucleo.erros.EnvioJaCanceladoException;
import br.pucminas.despacha.nucleo.erros.RecursoNaoEncontradoException;
import br.pucminas.despacha.nucleo.erros.TransportadoraIndisponivelException;
import br.pucminas.despacha.nucleo.plugins.ExecutorPlugins;
import br.pucminas.despacha.nucleo.plugins.PluginCarregado;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import br.pucminas.despacha.spi.EnvioCriado;
import br.pucminas.despacha.spi.PedidoEnvio;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/**
 * RN17: a shipment comes from one option of a still valid quote, at the quoted price,
 * created by the same plugin that offered the option. A quote creates at most one shipment.
 */
public class ServicoEnvio {

    private static final Logger LOG = System.getLogger(ServicoEnvio.class.getName());

    private final CotacaoRepositorio cotacoes;
    private final EnvioRepositorio envios;
    private final PluginAtivoRepositorio pluginsAtivos;
    private final RegistroPlugins registro;
    private final ExecutorPlugins executor;
    private final Clock relogio;

    public ServicoEnvio(CotacaoRepositorio cotacoes, EnvioRepositorio envios, PluginAtivoRepositorio pluginsAtivos,
                        RegistroPlugins registro, ExecutorPlugins executor, Clock relogio) {
        this.cotacoes = cotacoes;
        this.envios = envios;
        this.pluginsAtivos = pluginsAtivos;
        this.registro = registro;
        this.executor = executor;
        this.relogio = relogio;
    }

    public Envio criar(long cotacaoId, long opcaoId, String numeroPedidoLoja) {
        Cotacao cotacao = cotacoes.buscar(cotacaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cotação %d não encontrada.".formatted(cotacaoId)));
        OpcaoFrete opcao = cotacao.opcao(opcaoId).orElseThrow(() -> new RecursoNaoEncontradoException(
                "A opção %d não pertence à cotação %d.".formatted(opcaoId, cotacaoId)));
        Instant agora = relogio.instant();
        if (cotacao.expiradaEm(agora)) {
            throw new CotacaoExpiradaException("A cotação %d expirou em %s. Faça uma nova cotação."
                    .formatted(cotacaoId, cotacao.expiraEm()));
        }
        if (envios.existeParaCotacao(cotacaoId)) {
            throw cotacaoJaUtilizada(cotacaoId);
        }

        PluginCarregado plugin = pluginQueOfereceu(opcao);
        Map<String, String> configuracao = configuracao(cotacao.lojaId(), plugin.id());
        long numero = envios.proximoNumero();
        PedidoEnvio pedido = new PedidoEnvio(numero, LocalDate.ofInstant(agora, relogio.getZone()), numeroPedidoLoja,
                opcao.servico(), opcao.modalidade(), cotacao.origem(), cotacao.destino(), cotacao.pacote(),
                opcao.precoFinal());
        EnvioCriado criado = executor.executar(plugin, transportadora -> transportadora.criarEnvio(pedido, configuracao));
        if (criado == null || criado.codigoRastreio() == null || criado.codigoRastreio().isBlank()) {
            throw new TransportadoraIndisponivelException(
                    "%s não devolveu um código de rastreio.".formatted(plugin.nome()), null);
        }

        Envio envio = new Envio(numero, cotacaoId, opcao, numeroPedidoLoja, criado.codigoRastreio(), criado.etiqueta(),
                StatusEnvio.CRIADO, agora, null);
        try {
            return envios.salvar(envio);
        } catch (CotacaoJaUtilizadaException concorrente) {
            desfazerNaTransportadora(plugin, criado.codigoRastreio(), configuracao);
            throw concorrente;
        }
    }

    public Envio buscar(long envioId) {
        return envios.buscar(envioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Envio %d não encontrado.".formatted(envioId)));
    }

    public Envio cancelar(long envioId) {
        Envio envio = buscar(envioId);
        if (envio.cancelado()) {
            throw new EnvioJaCanceladoException("O envio %d já foi cancelado.".formatted(envioId));
        }
        PluginCarregado plugin = pluginQueOfereceu(envio.opcao());
        Cotacao cotacao = cotacoes.buscar(envio.cotacaoId()).orElseThrow();
        Map<String, String> configuracao = configuracao(cotacao.lojaId(), plugin.id());
        executor.executar(plugin, transportadora -> {
            transportadora.cancelarEnvio(envio.codigoRastreio(), configuracao);
            return Boolean.TRUE;
        });
        return envios.salvar(envio.cancelar(relogio.instant()));
    }

    private PluginCarregado pluginQueOfereceu(OpcaoFrete opcao) {
        return registro.buscar(opcao.pluginId()).orElseThrow(() -> new TransportadoraIndisponivelException(
                "%s não está mais instalada.".formatted(opcao.transportadora()), null));
    }

    /** The frozen quote is honoured even if the store switched the plugin off afterwards. */
    private Map<String, String> configuracao(long lojaId, String pluginId) {
        return pluginsAtivos.buscar(lojaId, pluginId).map(PluginAtivo::configuracao).orElse(Map.of());
    }

    /** Two requests raced for the same quote: the loser undoes its shipment at the carrier. */
    private void desfazerNaTransportadora(PluginCarregado plugin, String codigoRastreio, Map<String, String> configuracao) {
        try {
            executor.executar(plugin, transportadora -> {
                transportadora.cancelarEnvio(codigoRastreio, configuracao);
                return Boolean.TRUE;
            });
        } catch (TransportadoraIndisponivelException erro) {
            LOG.log(Level.ERROR, "Envio {0} ficou criado na transportadora sem registro no Despacha", codigoRastreio);
        }
    }

    private static CotacaoJaUtilizadaException cotacaoJaUtilizada(long cotacaoId) {
        return new CotacaoJaUtilizadaException("A cotação %d já gerou um envio.".formatted(cotacaoId));
    }
}
