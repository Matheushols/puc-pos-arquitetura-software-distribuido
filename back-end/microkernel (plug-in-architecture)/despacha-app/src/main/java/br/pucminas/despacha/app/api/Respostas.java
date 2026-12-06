package br.pucminas.despacha.app.api;

import br.pucminas.despacha.app.api.dto.CotacaoResponse;
import br.pucminas.despacha.app.api.dto.EnvioResponse;
import br.pucminas.despacha.app.api.dto.LojaResponse;
import br.pucminas.despacha.app.api.dto.PluginAtivoResponse;
import br.pucminas.despacha.app.api.dto.PluginResponse;
import br.pucminas.despacha.app.api.dto.RegraFreteGratisResponse;
import br.pucminas.despacha.app.api.dto.SaudePluginResponse;
import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.Envio;
import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import br.pucminas.despacha.nucleo.dominio.ResultadoPlugin;
import br.pucminas.despacha.nucleo.plugins.EstadoDisjuntor;
import br.pucminas.despacha.nucleo.plugins.PluginCarregado;
import br.pucminas.despacha.spi.CampoConfiguracao;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.Local;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Domain to JSON. Money and weights always leave with two decimal places (section 14.1). */
final class Respostas {

    static final String SEGREDO_MASCARADO = "********";

    private Respostas() {
    }

    static LojaResponse loja(Loja loja) {
        return new LojaResponse(loja.id(), loja.nome(), loja.cnpj(), loja.cepOrigem());
    }

    /** Secret fields never come back in a response (section 17). */
    static PluginAtivoResponse pluginAtivo(PluginAtivo ativo, PluginCarregado plugin) {
        Set<String> secretos = plugin.descricao().esquemaConfiguracao().stream()
                .filter(CampoConfiguracao::secreto)
                .map(CampoConfiguracao::nome)
                .collect(Collectors.toSet());
        Map<String, String> configuracao = new TreeMap<>(ativo.configuracao());
        configuracao.replaceAll((campo, valor) -> secretos.contains(campo) ? SEGREDO_MASCARADO : valor);
        return new PluginAtivoResponse(ativo.pluginId(), plugin.nome(), ativo.ativo(), configuracao, ativo.ativadoEm());
    }

    static RegraFreteGratisResponse regra(RegraFreteGratis regra) {
        return new RegraFreteGratisResponse(duasCasas(regra.valorMinimo()), regra.modalidade(), regra.ativa());
    }

    static PluginResponse plugin(PluginCarregado plugin) {
        DescricaoPlugin descricao = plugin.descricao();
        return new PluginResponse(descricao.id(), descricao.nome(), descricao.versao(), descricao.versaoContrato(),
                descricao.esquemaConfiguracao().stream()
                        .map(campo -> new PluginResponse.Campo(campo.nome(), campo.descricao(), campo.obrigatorio(),
                                campo.secreto()))
                        .toList());
    }

    static SaudePluginResponse saude(PluginCarregado plugin) {
        EstadoDisjuntor estado = plugin.disjuntor().estado();
        return new SaudePluginResponse(plugin.id(), plugin.nome(), estado.suspenso() ? "SUSPENSO" : "DISPONIVEL",
                estado.falhasSeguidas(), estado.suspensoAte());
    }

    static CotacaoResponse cotacao(Cotacao cotacao) {
        Local destino = cotacao.destino();
        return new CotacaoResponse(cotacao.id(), cotacao.expiraEm(),
                new CotacaoResponse.Destino(destino.cep(), destino.cidade(), destino.uf(), destino.capital()),
                new CotacaoResponse.Pesos(duasCasas(cotacao.pacote().pesoRealKg()), duasCasas(cotacao.pesoCubadoKg()),
                        duasCasas(cotacao.pacote().pesoTaxadoKg())),
                cotacao.opcoes().stream().map(Respostas::opcao).toList(),
                cotacao.resultados().stream().map(Respostas::resultado).toList(),
                cotacao.avisos());
    }

    static EnvioResponse envio(Envio envio) {
        OpcaoFrete opcao = envio.opcao();
        return new EnvioResponse(envio.id(), envio.cotacaoId(), envio.numeroPedidoLoja(), opcao.transportadora(),
                opcao.servico(), duasCasas(opcao.precoFinal()), envio.codigoRastreio(), envio.status(), envio.etiqueta(),
                envio.criadoEm(), envio.canceladoEm());
    }

    private static CotacaoResponse.Opcao opcao(OpcaoFrete opcao) {
        return new CotacaoResponse.Opcao(opcao.id(), opcao.transportadora(), opcao.servico(), opcao.modalidade(),
                duasCasas(opcao.precoOriginal()), duasCasas(opcao.precoFinal()), opcao.gratis(), opcao.prazoDiasUteis(),
                opcao.destaques().stream().sorted().toList());
    }

    private static CotacaoResponse.ResultadoPorPlugin resultado(ResultadoPlugin resultado) {
        return new CotacaoResponse.ResultadoPorPlugin(resultado.pluginId(), resultado.status(), resultado.motivo(),
                resultado.duracaoMs());
    }

    private static BigDecimal duasCasas(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
