package br.pucminas.despacha.spi;

import java.util.Map;

/**
 * Contract 1.x between the core and a carrier plugin (section 9).
 * Implementations are discovered by {@link java.util.ServiceLoader} through
 * {@code META-INF/services/br.pucminas.despacha.spi.PluginTransportadora}.
 */
public interface PluginTransportadora {

    /** Identity and configuration schema. Called once, at startup. */
    DescricaoPlugin descrever();

    /** Throws {@link ConfiguracaoInvalidaException} with a readable message when the configuration is wrong. */
    void validarConfiguracao(Map<String, String> configuracao);

    /** Must have no side effect and answer within 2 seconds. "Not served" is a {@link NaoAtende}, never an exception. */
    ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao);

    /** Creates the shipment at the carrier and returns the tracking code and the label. */
    EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao);

    void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao);
}
