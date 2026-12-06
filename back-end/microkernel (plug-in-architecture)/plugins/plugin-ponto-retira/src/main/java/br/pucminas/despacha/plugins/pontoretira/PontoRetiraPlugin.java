package br.pucminas.despacha.plugins.pontoretira;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.CampoConfiguracao;
import br.pucminas.despacha.spi.Contrato;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.EnvioCriado;
import br.pucminas.despacha.spi.LeitorConfiguracao;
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
import java.util.Optional;

/** Ponto Retira: the buyer picks the package up at a partner point; cheaper, with tight limits (section 10.3). */
public class PontoRetiraPlugin implements PluginTransportadora {

    static final String ID = "ponto-retira";
    private static final String SERVICO = "Retirada";
    private static final String PREFIXO_RASTREIO = "PR";
    private static final int MAIOR_LADO_MAXIMO_CM = 40;
    private static final int SOMA_MAXIMA_CM = 90;
    private static final BigDecimal PESO_MAXIMO_KG = new BigDecimal("5");
    private static final BigDecimal PRECO_MESMA_UF = new BigDecimal("12.90");
    private static final BigDecimal PRECO_OUTRA_UF = new BigDecimal("19.90");
    private static final BigDecimal VALOR_POR_KG_EXCEDENTE = new BigDecimal("1.50");
    private static final BigDecimal PESO_INCLUIDO_KG = BigDecimal.ONE;
    private static final int PRAZO_MESMA_UF = 4;
    private static final int PRAZO_OUTRA_UF = 7;

    @Override
    public DescricaoPlugin descrever() {
        return new DescricaoPlugin(ID, "Ponto Retira", "1.0.0", Contrato.VERSAO, List.of(
                CampoConfiguracao.obrigatorio(CidadesComPonto.CAMPO,
                        "Cidades com ponto parceiro no formato Cidade/UF, separadas por ';'")));
    }

    @Override
    public void validarConfiguracao(Map<String, String> configuracao) {
        CidadesComPonto.ler(LeitorConfiguracao.de(configuracao));
    }

    /** Checks run in the order of section 10.3; the first one that fails is the reason given. */
    @Override
    public ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao) {
        Optional<String> foraDosLimites = verificarLimites(pedido.pacote());
        if (foraDosLimites.isPresent()) {
            return new NaoAtende(foraDosLimites.get());
        }
        if (!CidadesComPonto.ler(LeitorConfiguracao.de(configuracao)).temPonto(pedido.destino())) {
            return new NaoAtende("Sem ponto de retirada em %s/%s"
                    .formatted(pedido.destino().cidade(), pedido.destino().uf()));
        }
        boolean mesmaUf = pedido.destino().mesmaUf(pedido.origem());
        return Atende.com(new OpcaoOferecida(SERVICO, Modalidade.RETIRADA, preco(pedido.pacote(), mesmaUf),
                mesmaUf ? PRAZO_MESMA_UF : PRAZO_OUTRA_UF));
    }

    @Override
    public EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao) {
        String codigo = "%s-%s-%06d".formatted(PREFIXO_RASTREIO, pedido.destino().uf(), pedido.numeroEnvio());
        String etiqueta = """
                PONTO RETIRA · retirada em ponto parceiro
                Código: %s
                Pedido: %s
                Retirar em: %s/%s
                Apresente um documento com foto na retirada.""".formatted(codigo, pedido.numeroPedidoLoja(),
                pedido.destino().cidade(), pedido.destino().uf());
        return new EnvioCriado(codigo, etiqueta);
    }

    @Override
    public void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao) {
        if (codigoRastreio == null || !codigoRastreio.startsWith(PREFIXO_RASTREIO + "-")) {
            throw new IllegalArgumentException("Código não é da Ponto Retira: " + codigoRastreio);
        }
    }

    private static Optional<String> verificarLimites(Pacote pacote) {
        if (pacote.maiorLado() > MAIOR_LADO_MAXIMO_CM) {
            return Optional.of("Maior lado (%d cm) acima de 40 cm".formatted(pacote.maiorLado()));
        }
        if (pacote.somaDimensoes() > SOMA_MAXIMA_CM) {
            return Optional.of("Soma das dimensões (%d cm) acima de 90 cm".formatted(pacote.somaDimensoes()));
        }
        if (pacote.pesoTaxadoKg().compareTo(PESO_MAXIMO_KG) > 0) {
            return Optional.of("Peso taxado (%s kg) acima de 5 kg".formatted(pacote.pesoTaxadoKg()));
        }
        return Optional.empty();
    }

    private static BigDecimal preco(Pacote pacote, boolean mesmaUf) {
        BigDecimal excedente = pacote.pesoTaxadoKg().subtract(PESO_INCLUIDO_KG).max(BigDecimal.ZERO);
        BigDecimal base = mesmaUf ? PRECO_MESMA_UF : PRECO_OUTRA_UF;
        return base.add(excedente.multiply(VALOR_POR_KG_EXCEDENTE)).setScale(2, RoundingMode.HALF_UP);
    }
}
