package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.cep.FaixaCep;
import br.pucminas.despacha.nucleo.cep.TabelaCep;
import br.pucminas.despacha.nucleo.plugins.PluginCarregado;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Runs once at startup, before any request: mirrors the plugins loaded by the registry into
 * plugin_instalado (rows of removed plugins stay, for the history) and checks the ZIP table has no overlap.
 */
@Component
class SincronizadorDeReferencias implements InitializingBean {

    private final RegistroPlugins registro;
    private final PluginInstaladoJpa instalados;
    private final TabelaCep tabelaCep;
    private final Clock relogio;

    SincronizadorDeReferencias(RegistroPlugins registro, PluginInstaladoJpa instalados, TabelaCep tabelaCep, Clock relogio) {
        this.registro = registro;
        this.instalados = instalados;
        this.tabelaCep = tabelaCep;
        this.relogio = relogio;
    }

    @Override
    public void afterPropertiesSet() {
        Instant agora = relogio.instant();
        for (PluginCarregado plugin : registro.instalados()) {
            var descricao = plugin.descricao();
            instalados.save(new PluginInstaladoEntity(descricao.id(), descricao.nome(), descricao.versao(),
                    descricao.versaoContrato(), agora));
        }
        FaixaCep.verificarSemSobreposicao(tabelaCep.faixas());
    }
}
