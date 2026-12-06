package br.pucminas.despacha.plugins.jatoexpresso;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.CampoConfiguracao;
import br.pucminas.despacha.spi.Contrato;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.EnvioCriado;
import br.pucminas.despacha.spi.LeitorConfiguracao;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PedidoEnvio;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.ResultadoCotacao;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Jato Expresso: fast delivery to state capitals only, priced per kilometre (section 10.2). */
public class JatoExpressoPlugin implements PluginTransportadora {

    static final String ID = "jato-expresso";
    private static final String SERVICO = "Expresso";
    private static final String PREFIXO_RASTREIO = "JE";

    private final CalculadoraDistancia distancia = new CalculadoraDistancia();

    @Override
    public DescricaoPlugin descrever() {
        return new DescricaoPlugin(ID, "Jato Expresso", "1.0.0", Contrato.VERSAO, List.of(
                CampoConfiguracao.obrigatorio(Tarifa.TAXA_BASE, "Taxa fixa por envio, em R$"),
                CampoConfiguracao.obrigatorio(Tarifa.VALOR_POR_KM, "Valor por km rodado, em R$"),
                CampoConfiguracao.obrigatorio(Tarifa.VALOR_POR_KG, "Valor por kg de peso taxado, em R$"),
                CampoConfiguracao.obrigatorio(Tarifa.FATOR_RODOVIARIO, "Multiplicador da linha reta para estimar a estrada"),
                CampoConfiguracao.obrigatorio(Tarifa.PESO_MAXIMO_KG, "Peso taxado máximo aceito, em kg"),
                CampoConfiguracao.obrigatorio(Tarifa.KM_POR_DIA_UTIL, "Quilômetros percorridos por dia útil")));
    }

    @Override
    public void validarConfiguracao(Map<String, String> configuracao) {
        Tarifa.ler(LeitorConfiguracao.de(configuracao));
    }

    @Override
    public ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao) {
        if (!pedido.destino().capital()) {
            return new NaoAtende("Destino não é capital");
        }
        Tarifa tarifa = Tarifa.ler(LeitorConfiguracao.de(configuracao));
        BigDecimal pesoTaxado = pedido.pacote().pesoTaxadoKg();
        if (pesoTaxado.compareTo(tarifa.pesoMaximoKg()) > 0) {
            return new NaoAtende("Peso taxado (%s kg) acima de %s kg"
                    .formatted(pesoTaxado, tarifa.pesoMaximoKg().stripTrailingZeros().toPlainString()));
        }
        BigDecimal km = distancia.estradaKm(pedido.origem(), pedido.destino(), tarifa.fatorRodoviario());
        return Atende.com(new OpcaoOferecida(SERVICO, Modalidade.DOMICILIO, tarifa.preco(km, pesoTaxado),
                tarifa.prazoDiasUteis(km)));
    }

    @Override
    public EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao) {
        String codigo = "%s%05d%s".formatted(PREFIXO_RASTREIO, pedido.numeroEnvio(),
                DateTimeFormatter.ofPattern("yyMMdd").format(pedido.data()));
        String etiqueta = """
                JATO EXPRESSO
                %s · pedido %s
                Para: %s/%s (CEP %s)
                De: %s/%s (CEP %s)
                %d x %d x %d cm · %s kg""".formatted(codigo, pedido.numeroPedidoLoja(),
                pedido.destino().cidade(), pedido.destino().uf(), pedido.destino().cep(),
                pedido.origem().cidade(), pedido.origem().uf(), pedido.origem().cep(),
                pedido.pacote().comprimentoCm(), pedido.pacote().larguraCm(), pedido.pacote().alturaCm(),
                pedido.pacote().pesoTaxadoKg());
        return new EnvioCriado(codigo, etiqueta);
    }

    @Override
    public void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao) {
        if (codigoRastreio == null || !codigoRastreio.startsWith(PREFIXO_RASTREIO)) {
            throw new IllegalArgumentException("Código de rastreio não é da Jato Expresso: " + codigoRastreio);
        }
    }
}
