package br.pucminas.plantao.apresentacao;

import br.pucminas.plantao.TesteDeIntegracao;
import br.pucminas.plantao.apresentacao.fila.AlertaViewModel;
import br.pucminas.plantao.apresentacao.fila.LinhaFilaViewModel;
import br.pucminas.plantao.apresentacao.fila.PainelFilaViewModel;
import br.pucminas.plantao.apresentacao.tv.TvSalaEsperaViewModel;
import br.pucminas.plantao.modelo.dados.DadosTriagem;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static br.pucminas.plantao.modelo.Exemplos.SEXTA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * T20 without a browser: two open screens are two ViewModels over the same model. What one user does reaches
 * the other screen through the event bus in under a second.
 */
class AoVivoIT extends TesteDeIntegracao {

    @Autowired
    ObjectProvider<PainelFilaViewModel> paineis;

    @Autowired
    ObjectProvider<TvSalaEsperaViewModel> tvs;

    @Autowired
    ServicoAtendimento atendimento;

    @Autowired
    ServicoChamadas chamadas;

    private final List<ViewModelAoVivo> abertos = new ArrayList<>();

    @AfterEach
    void fecharAsTelas() {
        abertos.forEach(ViewModelAoVivo::desativar);
    }

    @Test
    @DisplayName("T20: a enfermeira classifica e o painel dos dois médicos mostra a linha em menos de 1 s")
    void t20DuasTelas() {
        PainelFilaViewModel helena = abrir(paineis.getObject());
        PainelFilaViewModel otavio = abrir(paineis.getObject());
        TvSalaEsperaViewModel tv = abrir(tvs.getObject());
        Map<String, UUID> ids = atendimentosPorSenha();

        relogio.ajustar(SEXTA + "T19:10");
        como("enfermeiro", () -> atendimento.classificar(ids.get("P04"),
                new DadosTriagem("dor torácica", SinaisVitais.nenhum(), Cor.LARANJA)));

        await().atMost(Duration.ofSeconds(1)).untilAsserted(() -> {
            assertThat(helena.fila().itens()).extracting(LinhaFilaViewModel::senha).containsExactly("P04");
            assertThat(otavio.fila().itens()).extracting(LinhaFilaViewModel::senha).containsExactly("P04");
        });

        como("helena", () -> chamadas.chamarProximo(C1));

        await().atMost(Duration.ofSeconds(1)).untilAsserted(() -> {
            assertThat(otavio.fila().itens()).isEmpty();
            assertThat(tv.senhaAtual().get()).isEqualTo("P04");
            assertThat(tv.tocarAviso().get()).isTrue();
        });
    }

    @Test
    @DisplayName("RN06: o tique do relógio estoura o alvo e o alerta de reavaliação aparece no painel")
    void alertaDeReavaliacao() {
        PainelFilaViewModel painel = abrir(paineis.getObject());
        Map<String, UUID> ids = atendimentosPorSenha();
        relogio.ajustar(SEXTA + "T20:15");
        como("enfermeiro", () -> atendimento.classificar(ids.get("P11"),
                new DadosTriagem("dor abdominal", SinaisVitais.nenhum(), Cor.LARANJA)));
        await().atMost(Duration.ofSeconds(1)).until(() -> painel.fila().itens().size() == 1);

        relogio.tique(Duration.ofMinutes(11));

        await().atMost(Duration.ofSeconds(1)).untilAsserted(() ->
                assertThat(painel.alertas().itens()).extracting(AlertaViewModel::senha).containsExactly("P11"));
        assertThat(painel.fila().itens().getFirst().textoEspera().get()).isEqualTo("11 min / alvo 10 min");
    }

    private <T extends ViewModelAoVivo> T abrir(T viewModel) {
        viewModel.ativar();
        abertos.add(viewModel);
        return viewModel;
    }
}
