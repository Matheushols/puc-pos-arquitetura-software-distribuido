package br.pucminas.despacha.plugins.rotapostal;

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
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Rota Postal: national network, home delivery, price table per region and weight band (section 10.1). */
public class RotaPostalPlugin implements PluginTransportadora {

    static final String ID = "rota-postal";
    static final String UFS_VIZINHAS = "ufsVizinhas";
    private static final String SERVICO = "Econômico";
    private static final String PREFIXO_RASTREIO = "RP";
    private static final BigDecimal PESO_MAXIMO_KG = new BigDecimal("30");
    private static final int MAIOR_LADO_MAXIMO_CM = 100;
    private static final int SOMA_MAXIMA_CM = 200;
    private static final int ACRESCIMO_INTERIOR_DIAS = 2;
    private static final DateTimeFormatter DATA_RASTREIO = DateTimeFormatter.BASIC_ISO_DATE;

    @Override
    public DescricaoPlugin descrever() {
        return new DescricaoPlugin(ID, "Rota Postal", "1.0.0", Contrato.VERSAO, List.of(
                CampoConfiguracao.obrigatorio(UFS_VIZINHAS, "UFs vizinhas da origem, separadas por vírgula"),
                campoTabela(Regiao.LOCAL), campoTabela(Regiao.REGIONAL), campoTabela(Regiao.NACIONAL)));
    }

    @Override
    public void validarConfiguracao(Map<String, String> configuracao) {
        LeitorConfiguracao leitor = LeitorConfiguracao.de(configuracao);
        TabelaPrecos.ler(leitor);
        ufsVizinhas(leitor);
    }

    @Override
    public ResultadoCotacao cotar(PedidoCotacao pedido, Map<String, String> configuracao) {
        Optional<String> foraDosLimites = verificarLimites(pedido.pacote());
        if (foraDosLimites.isPresent()) {
            return new NaoAtende(foraDosLimites.get());
        }
        LeitorConfiguracao leitor = LeitorConfiguracao.de(configuracao);
        Regiao regiao = Regiao.entre(pedido.origem(), pedido.destino(), ufsVizinhas(leitor));
        BigDecimal preco = TabelaPrecos.ler(leitor).preco(regiao, pedido.pacote().pesoTaxadoKg());
        return Atende.com(new OpcaoOferecida(SERVICO, Modalidade.DOMICILIO, preco, prazo(regiao, pedido)));
    }

    @Override
    public EnvioCriado criarEnvio(PedidoEnvio pedido, Map<String, String> configuracao) {
        String codigo = "%s%s%05d".formatted(PREFIXO_RASTREIO, DATA_RASTREIO.format(pedido.data()), pedido.numeroEnvio());
        String etiqueta = """
                ROTA POSTAL · %s
                Rastreio: %s
                Pedido da loja: %s
                Remetente: CEP %s · %s/%s
                Destinatário: CEP %s · %s/%s
                Peso taxado: %s kg""".formatted(pedido.servico(), codigo, pedido.numeroPedidoLoja(),
                pedido.origem().cep(), pedido.origem().cidade(), pedido.origem().uf(),
                pedido.destino().cep(), pedido.destino().cidade(), pedido.destino().uf(), pedido.pacote().pesoTaxadoKg());
        return new EnvioCriado(codigo, etiqueta);
    }

    @Override
    public void cancelarEnvio(String codigoRastreio, Map<String, String> configuracao) {
        if (codigoRastreio == null || !codigoRastreio.startsWith(PREFIXO_RASTREIO)) {
            throw new IllegalArgumentException("Código de rastreio não é da Rota Postal: " + codigoRastreio);
        }
    }

    private static Optional<String> verificarLimites(Pacote pacote) {
        if (pacote.pesoTaxadoKg().compareTo(PESO_MAXIMO_KG) > 0) {
            return Optional.of("Peso taxado (%s kg) acima de 30 kg".formatted(pacote.pesoTaxadoKg()));
        }
        if (pacote.maiorLado() > MAIOR_LADO_MAXIMO_CM) {
            return Optional.of("Maior lado (%d cm) acima de 100 cm".formatted(pacote.maiorLado()));
        }
        if (pacote.somaDimensoes() > SOMA_MAXIMA_CM) {
            return Optional.of("Soma das dimensões (%d cm) acima de 200 cm".formatted(pacote.somaDimensoes()));
        }
        return Optional.empty();
    }

    private static int prazo(Regiao regiao, PedidoCotacao pedido) {
        int acrescimo = pedido.destino().capital() ? 0 : ACRESCIMO_INTERIOR_DIAS;
        return regiao.prazoBaseDiasUteis() + acrescimo;
    }

    private static Set<String> ufsVizinhas(LeitorConfiguracao leitor) {
        return Set.copyOf(leitor.lista(UFS_VIZINHAS, ",").stream().map(uf -> uf.toUpperCase(Locale.ROOT)).toList());
    }

    private static CampoConfiguracao campoTabela(Regiao regiao) {
        return CampoConfiguracao.obrigatorio(TabelaPrecos.PREFIXO + regiao.name(),
                "Preços %s até 1, 2, 5 e 10 kg e o kg adicional, separados por ';'".formatted(regiao.name()));
    }
}
