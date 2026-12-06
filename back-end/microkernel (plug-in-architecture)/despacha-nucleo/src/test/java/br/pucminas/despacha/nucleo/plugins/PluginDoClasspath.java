package br.pucminas.despacha.nucleo.plugins;

import br.pucminas.despacha.spi.Contrato;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.EnvioCriado;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PedidoEnvio;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.ResultadoCotacao;

import java.util.List;
import java.util.Map;

/** Declared in the test META-INF/services file, to prove discovery by ServiceLoader. */
public class PluginDoClasspath implements PluginTransportadora {

    @Override
    public DescricaoPlugin descrever() {
        return new DescricaoPlugin("do-classpath", "Do Classpath", "1.0.0", Contrato.VERSAO, List.of());
    }

    @Override
    public void validarConfiguracao(Map<String, String> configuracao) {
    }

    @Override
    public ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao) {
        return new NaoAtende("Só existe para o teste");
    }

    @Override
    public EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao) {
        throw new UnsupportedOperationException();
    }
}
