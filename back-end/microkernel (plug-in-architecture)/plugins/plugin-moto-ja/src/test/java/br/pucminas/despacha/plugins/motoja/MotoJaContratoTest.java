package br.pucminas.despacha.plugins.motoja;

import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.testes.ContratoPluginTest;

import java.util.List;
import java.util.Map;

import static br.pucminas.despacha.spi.testes.Exemplos.BELO_HORIZONTE;
import static br.pucminas.despacha.spi.testes.Exemplos.KIT_PRESENTES;
import static br.pucminas.despacha.spi.testes.Exemplos.SALVADOR;
import static br.pucminas.despacha.spi.testes.Exemplos.deBeloHorizonte;

class MotoJaContratoTest extends ContratoPluginTest {

    static final Map<String, String> CONFIGURACAO = Map.of("valorBase", "9.90", "valorPorKg", "1.20", "pesoMaximoKg", "15");

    @Override
    protected PluginTransportadora plugin() {
        return new MotoJaPlugin();
    }

    @Override
    protected Map<String, String> configuracaoValida() {
        return CONFIGURACAO;
    }

    @Override
    protected List<PedidoCotacao> pedidosDeExemplo() {
        return List.of(deBeloHorizonte(BELO_HORIZONTE, KIT_PRESENTES), deBeloHorizonte(SALVADOR, KIT_PRESENTES));
    }
}
