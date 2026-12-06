package br.pucminas.despacha.plugins.motoja;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.CampoConfiguracao;
import br.pucminas.despacha.spi.Contrato;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.EnvioCriado;
import br.pucminas.despacha.spi.LeitorConfiguracao;
import br.pucminas.despacha.spi.Local;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import br.pucminas.despacha.spi.Pacote;
import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PedidoEnvio;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.ResultadoCotacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Moto Já: same-day motorcycle courier inside the origin city. The fourth carrier of section 20, step 10:
 * a new module that only knows the contract, with zero lines changed in the core, the API or the other plugins.
 */
public class MotoJaPlugin implements PluginTransportadora {

    static final String VALOR_BASE = "valorBase";
    static final String VALOR_POR_KG = "valorPorKg";
    static final String PESO_MAXIMO_KG = "pesoMaximoKg";
    private static final String SERVICO = "Mesmo dia";
    private static final String PREFIXO_RASTREIO = "MJ";
    private static final int MAIOR_LADO_MAXIMO_CM = 60;
    private static final int PRAZO_DIAS_UTEIS = 1;

    @Override
    public DescricaoPlugin descrever() {
        return new DescricaoPlugin("moto-ja", "Moto Já", "1.0.0", Contrato.VERSAO, List.of(
                CampoConfiguracao.obrigatorio(VALOR_BASE, "Valor fixo da corrida, em R$"),
                CampoConfiguracao.obrigatorio(VALOR_POR_KG, "Valor por kg de peso taxado, em R$"),
                CampoConfiguracao.obrigatorio(PESO_MAXIMO_KG, "Peso taxado máximo que cabe no baú, em kg")));
    }

    @Override
    public void validarConfiguracao(Map<String, String> configuracao) {
        Tarifa.ler(configuracao);
    }

    @Override
    public ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao) {
        if (!mesmaCidade(pedido.origem(), pedido.destino())) {
            return new NaoAtende("Só entrega na mesma cidade da origem");
        }
        Tarifa tarifa = Tarifa.ler(configuracao);
        Pacote pacote = pedido.pacote();
        if (pacote.maiorLado() > MAIOR_LADO_MAXIMO_CM) {
            return new NaoAtende("Maior lado (%d cm) não cabe no baú de 60 cm".formatted(pacote.maiorLado()));
        }
        if (pacote.pesoTaxadoKg().compareTo(tarifa.pesoMaximoKg()) > 0) {
            return new NaoAtende("Peso taxado (%s kg) acima do limite da moto".formatted(pacote.pesoTaxadoKg()));
        }
        BigDecimal preco = tarifa.valorBase().add(tarifa.valorPorKg().multiply(pacote.pesoTaxadoKg()))
                .setScale(2, RoundingMode.HALF_UP);
        return Atende.com(new OpcaoOferecida(SERVICO, Modalidade.DOMICILIO, preco, PRAZO_DIAS_UTEIS));
    }

    @Override
    public EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao) {
        String codigo = PREFIXO_RASTREIO + pedido.numeroEnvio();
        String etiqueta = "MOTO JÁ · corrida %s · pedido %s · entregar em CEP %s (%s)".formatted(codigo,
                pedido.numeroPedidoLoja(), pedido.destino().cep(), pedido.destino().cidade());
        return new EnvioCriado(codigo, etiqueta);
    }

    @Override
    public void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao) {
        if (codigoRastreio == null || !codigoRastreio.startsWith(PREFIXO_RASTREIO)) {
            throw new IllegalArgumentException("Corrida desconhecida: " + codigoRastreio);
        }
    }

    private static boolean mesmaCidade(Local origem, Local destino) {
        return origem.mesmaUf(destino) && origem.cidade().equalsIgnoreCase(destino.cidade());
    }

    private record Tarifa(BigDecimal valorBase, BigDecimal valorPorKg, BigDecimal pesoMaximoKg) {

        static Tarifa ler(Map<String, String> configuracao) {
            LeitorConfiguracao leitor = LeitorConfiguracao.de(configuracao);
            return new Tarifa(leitor.decimalPositivo(VALOR_BASE), leitor.decimalPositivo(VALOR_POR_KG),
                    leitor.decimalPositivo(PESO_MAXIMO_KG));
        }
    }
}
