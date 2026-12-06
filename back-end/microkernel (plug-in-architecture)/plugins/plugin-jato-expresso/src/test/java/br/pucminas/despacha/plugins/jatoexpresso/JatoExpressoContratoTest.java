package br.pucminas.despacha.plugins.jatoexpresso;

import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.testes.ContratoPluginTest;

import java.util.List;
import java.util.Map;

import static br.pucminas.despacha.spi.testes.Exemplos.CAIXA_GRANDE;
import static br.pucminas.despacha.spi.testes.Exemplos.KIT_PRESENTES;
import static br.pucminas.despacha.spi.testes.Exemplos.MONTES_CLAROS;
import static br.pucminas.despacha.spi.testes.Exemplos.SALVADOR;
import static br.pucminas.despacha.spi.testes.Exemplos.deBeloHorizonte;

class JatoExpressoContratoTest extends ContratoPluginTest {

    @Override
    protected PluginTransportadora plugin() {
        return new JatoExpressoPlugin();
    }

    @Override
    protected Map<String, String> configuracaoValida() {
        return JatoExpressoPluginTest.CONFIGURACAO;
    }

    @Override
    protected List<PedidoCotacao> pedidosDeExemplo() {
        return List.of(deBeloHorizonte(SALVADOR, KIT_PRESENTES), deBeloHorizonte(MONTES_CLAROS, CAIXA_GRANDE));
    }
}
