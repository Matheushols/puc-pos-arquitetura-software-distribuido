package br.pucminas.despacha.app;

import br.pucminas.despacha.spi.CampoConfiguracao;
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

/** A carrier with a real-world-like API token, the case section 17 protects. Test only. */
public class PluginComSegredo implements PluginTransportadora {

    @Override
    public DescricaoPlugin descrever() {
        return new DescricaoPlugin("com-segredo", "Com Segredo", "1.0.0", Contrato.VERSAO, List.of(
                CampoConfiguracao.obrigatorio("conta", "Número da conta"),
                new CampoConfiguracao("token", "Token da API da transportadora", true, true)));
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
