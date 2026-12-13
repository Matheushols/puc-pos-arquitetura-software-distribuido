package br.pucminas.plantao.apresentacao;

import br.pucminas.plantao.apresentacao.fila.PainelFilaViewModel;
import br.pucminas.plantao.apresentacao.historico.HistoricoViewModel;
import br.pucminas.plantao.apresentacao.indicadores.IndicadoresViewModel;
import br.pucminas.plantao.apresentacao.triagem.RecepcaoViewModel;
import br.pucminas.plantao.apresentacao.triagem.TriagemViewModel;
import br.pucminas.plantao.apresentacao.tv.TvSalaEsperaViewModel;
import br.pucminas.plantao.modelo.entidades.RegrasDeChamada;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import br.pucminas.plantao.modelo.servicos.PoliticaTempoAlvo;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import br.pucminas.plantao.modelo.servicos.ServicoConsultorios;
import br.pucminas.plantao.modelo.servicos.ServicoHistorico;
import br.pucminas.plantao.modelo.servicos.UsuarioAtual;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

/**
 * Section 7.3, "one ViewModel per open screen": every ViewModel is a prototype, so each View that Vaadin creates
 * receives a new one. The ViewModels themselves stay plain Java, without Spring annotations.
 */
@Configuration
class ConfiguracaoViewModels {

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    PainelFilaViewModel painelFilaViewModel(ConsultasDoPlantao consultas, ServicoChamadas chamadas,
                                            ServicoConsultorios consultorios, ServicoAtendimento atendimentos,
                                            UsuarioAtual usuarioAtual, PoliticaTempoAlvo politica,
                                            RegrasDeChamada regras, BarramentoEventos barramento,
                                            Relogio relogio) {
        return new PainelFilaViewModel(consultas, chamadas, consultorios, atendimentos, usuarioAtual, politica,
                regras, barramento, relogio);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    TriagemViewModel triagemViewModel(ConsultasDoPlantao consultas, ServicoAtendimento servico,
                                      BarramentoEventos barramento, Relogio relogio) {
        return new TriagemViewModel(consultas, servico, barramento, relogio);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    RecepcaoViewModel recepcaoViewModel(ConsultasDoPlantao consultas, ServicoAtendimento servico,
                                        BarramentoEventos barramento, Relogio relogio) {
        return new RecepcaoViewModel(consultas, servico, barramento, relogio);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    TvSalaEsperaViewModel tvSalaEsperaViewModel(ConsultasDoPlantao consultas, BarramentoEventos barramento,
                                                Relogio relogio) {
        return new TvSalaEsperaViewModel(consultas, barramento, relogio);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    IndicadoresViewModel indicadoresViewModel(ConsultasDoPlantao consultas, BarramentoEventos barramento,
                                              Relogio relogio) {
        return new IndicadoresViewModel(consultas, barramento, relogio);
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    HistoricoViewModel historicoViewModel(ServicoHistorico servico, Relogio relogio) {
        return new HistoricoViewModel(servico, relogio);
    }
}
