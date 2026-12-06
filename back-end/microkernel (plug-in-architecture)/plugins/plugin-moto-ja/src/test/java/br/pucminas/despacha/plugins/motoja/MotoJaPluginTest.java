package br.pucminas.despacha.plugins.motoja;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static br.pucminas.despacha.plugins.motoja.MotoJaContratoTest.CONFIGURACAO;
import static br.pucminas.despacha.spi.testes.Exemplos.BELO_HORIZONTE;
import static br.pucminas.despacha.spi.testes.Exemplos.KIT_PRESENTES;
import static br.pucminas.despacha.spi.testes.Exemplos.MONTES_CLAROS;
import static br.pucminas.despacha.spi.testes.Exemplos.deBeloHorizonte;
import static br.pucminas.despacha.spi.testes.Exemplos.pacote;
import static org.assertj.core.api.Assertions.assertThat;

class MotoJaPluginTest {

    private final MotoJaPlugin plugin = new MotoJaPlugin();

    @Test
    void entregaNoMesmoDiaDentroDaCidadeDeOrigem() {
        assertThat(plugin.cotar(deBeloHorizonte(BELO_HORIZONTE, KIT_PRESENTES), CONFIGURACAO)).isEqualTo(Atende.com(
                new OpcaoOferecida("Mesmo dia", Modalidade.DOMICILIO, new BigDecimal("12.30"), 1)));
    }

    @Test
    void naoSaiDaCidadeNemLevaPacoteGrandeOuPesado() {
        assertThat(plugin.cotar(deBeloHorizonte(MONTES_CLAROS, KIT_PRESENTES), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Só entrega na mesma cidade da origem"));
        assertThat(plugin.cotar(deBeloHorizonte(BELO_HORIZONTE, pacote(70, 20, 20, "1.00", "5.00")), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Maior lado (70 cm) não cabe no baú de 60 cm"));
        assertThat(plugin.cotar(deBeloHorizonte(BELO_HORIZONTE, pacote(50, 40, 40, "16.00", "16.00")), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Peso taxado (16.00 kg) acima do limite da moto"));
    }
}
