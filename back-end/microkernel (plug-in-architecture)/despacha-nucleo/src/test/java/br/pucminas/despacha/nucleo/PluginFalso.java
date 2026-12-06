package br.pucminas.despacha.nucleo;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.ConfiguracaoInvalidaException;
import br.pucminas.despacha.spi.Contrato;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.EnvioCriado;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PedidoEnvio;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.ResultadoCotacao;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/** Test plugin that answers whatever the test wants: slow, broken, invalid or never serving (section 18.1). */
public class PluginFalso implements PluginTransportadora {

    private final String id;
    private final String nome;
    private final String versaoContrato;
    private Function<PedidoCotacao, ResultadoCotacao> resposta;
    private Duration demora = Duration.ZERO;
    private RuntimeException falhaNoEnvio;
    private final AtomicInteger cotacoes = new AtomicInteger();
    public final List<String> cancelados = new ArrayList<>();
    public final List<PedidoEnvio> envios = new ArrayList<>();

    private PluginFalso(String id, String nome, String versaoContrato) {
        this.id = id;
        this.nome = nome;
        this.versaoContrato = versaoContrato;
        this.resposta = pedido -> new NaoAtende("Sem resposta configurada");
    }

    public static PluginFalso com(String id, String nome) {
        return new PluginFalso(id, nome, Contrato.VERSAO);
    }

    public static PluginFalso comContrato(String id, String versaoContrato) {
        return new PluginFalso(id, id, versaoContrato);
    }

    public PluginFalso atende(String servico, Modalidade modalidade, String preco, int prazo) {
        OpcaoOferecida opcao = new OpcaoOferecida(servico, modalidade, new BigDecimal(preco), prazo);
        resposta = pedido -> Atende.com(opcao);
        return this;
    }

    public PluginFalso naoAtende(String motivo) {
        resposta = pedido -> new NaoAtende(motivo);
        return this;
    }

    public PluginFalso lanca(RuntimeException erro) {
        resposta = pedido -> {
            throw erro;
        };
        return this;
    }

    public PluginFalso demora(Duration quanto) {
        this.demora = quanto;
        return this;
    }

    public PluginFalso falhaAoCriarEnvio(RuntimeException erro) {
        this.falhaNoEnvio = erro;
        return this;
    }

    public int cotacoesRecebidas() {
        return cotacoes.get();
    }

    @Override
    public DescricaoPlugin descrever() {
        return new DescricaoPlugin(id, nome, "0.0.1", versaoContrato, List.of());
    }

    @Override
    public void validarConfiguracao(Map<String, String> configuracao) {
        if (!configuracao.containsKey("token")) {
            throw new ConfiguracaoInvalidaException("O campo token é obrigatório.");
        }
    }

    @Override
    public ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao) {
        cotacoes.incrementAndGet();
        dormir();
        return resposta.apply(pedido);
    }

    @Override
    public synchronized EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao) {
        if (falhaNoEnvio != null) {
            throw falhaNoEnvio;
        }
        envios.add(pedido);
        return new EnvioCriado(id.toUpperCase() + "-" + pedido.numeroEnvio(), "Etiqueta de " + pedido.numeroPedidoLoja());
    }

    @Override
    public synchronized void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao) {
        cancelados.add(codigoRastreio);
    }

    private void dormir() {
        if (demora.isZero()) {
            return;
        }
        try {
            Thread.sleep(demora);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** A plugin whose description itself blows up. */
    public static class Quebrado extends PluginFalso {

        public Quebrado() {
            super("quebrado", "Quebrado", Contrato.VERSAO);
        }

        @Override
        public DescricaoPlugin descrever() {
            throw new IllegalStateException("Sem descrição");
        }
    }
}
