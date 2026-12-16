package br.pucminas.bloco.aplicacao.config;

import br.pucminas.bloco.casosdeuso.cadastro.CadastrarUnidades;
import br.pucminas.bloco.casosdeuso.cadastro.ConsultarUnidades;
import br.pucminas.bloco.casosdeuso.cadastro.ListarCondominios;
import br.pucminas.bloco.casosdeuso.cobranca.ConsultarCobrancasDaUnidade;
import br.pucminas.bloco.casosdeuso.cobranca.ConsultarInadimplencia;
import br.pucminas.bloco.casosdeuso.cobranca.EmitirCobrancas;
import br.pucminas.bloco.casosdeuso.cobranca.RegistrarPagamento;
import br.pucminas.bloco.casosdeuso.contas.GerarPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.despesas.LancarDespesa;
import br.pucminas.bloco.casosdeuso.fechamento.FecharMesERatear;
import br.pucminas.bloco.casosdeuso.portas.GeradorBoletos;
import br.pucminas.bloco.casosdeuso.portas.Notificador;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioDespesas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioRateios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioReservas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.casosdeuso.reserva.CancelarReserva;
import br.pucminas.bloco.casosdeuso.reserva.ReservarAreaComum;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Section 8.5: the use cases are plain objects; Spring only builds them, handing each one the adapters that
 * implement its ports. This is the only place where the two meet.
 */
@Configuration
class CasosDeUsoConfig {

    @Bean
    UnidadeDeTrabalho unidadeDeTrabalho(PlatformTransactionManager gerenciador) {
        TransactionTemplate transacao = new TransactionTemplate(gerenciador);
        return acao -> transacao.executeWithoutResult(status -> acao.run());
    }

    @Bean
    CadastrarUnidades cadastrarUnidades(RepositorioCondominios condominios, RepositorioUnidades unidades,
                                        UnidadeDeTrabalho transacao) {
        return new CadastrarUnidades(condominios, unidades, transacao);
    }

    @Bean
    ConsultarUnidades consultarUnidades(RepositorioCondominios condominios, RepositorioUnidades unidades) {
        return new ConsultarUnidades(condominios, unidades);
    }

    @Bean
    ListarCondominios listarCondominios(RepositorioCondominios condominios) {
        return new ListarCondominios(condominios);
    }

    @Bean
    LancarDespesa lancarDespesa(RepositorioCondominios condominios, RepositorioDespesas despesas,
                                RepositorioRateios rateios, UnidadeDeTrabalho transacao) {
        return new LancarDespesa(condominios, despesas, rateios, transacao);
    }

    @Bean
    FecharMesERatear fecharMesERatear(RepositorioCondominios condominios, RepositorioUnidades unidades,
                                      RepositorioDespesas despesas, RepositorioRateios rateios, Relogio relogio,
                                      UnidadeDeTrabalho transacao) {
        return new FecharMesERatear(condominios, unidades, despesas, rateios, relogio, transacao);
    }

    @Bean
    EmitirCobrancas emitirCobrancas(RepositorioCondominios condominios, RepositorioUnidades unidades,
                                    RepositorioRateios rateios, RepositorioCobrancas cobrancas,
                                    GeradorBoletos geradorBoletos, Notificador notificador, Relogio relogio,
                                    UnidadeDeTrabalho transacao) {
        return new EmitirCobrancas(condominios, unidades, rateios, cobrancas, geradorBoletos, notificador, relogio,
                transacao);
    }

    @Bean
    RegistrarPagamento registrarPagamento(RepositorioCobrancas cobrancas, RepositorioUnidades unidades,
                                          RepositorioCondominios condominios, UnidadeDeTrabalho transacao) {
        return new RegistrarPagamento(cobrancas, unidades, condominios, transacao);
    }

    @Bean
    ConsultarInadimplencia consultarInadimplencia(RepositorioCondominios condominios, RepositorioUnidades unidades,
                                                  RepositorioCobrancas cobrancas, Relogio relogio) {
        return new ConsultarInadimplencia(condominios, unidades, cobrancas, relogio);
    }

    @Bean
    ConsultarCobrancasDaUnidade consultarCobrancasDaUnidade(RepositorioUnidades unidades,
                                                            RepositorioCondominios condominios,
                                                            RepositorioCobrancas cobrancas, Relogio relogio) {
        return new ConsultarCobrancasDaUnidade(unidades, condominios, cobrancas, relogio);
    }

    @Bean
    ReservarAreaComum reservarAreaComum(RepositorioUnidades unidades, RepositorioReservas reservas,
                                        RepositorioCobrancas cobrancas, Relogio relogio,
                                        UnidadeDeTrabalho transacao) {
        return new ReservarAreaComum(unidades, reservas, cobrancas, relogio, transacao);
    }

    @Bean
    CancelarReserva cancelarReserva(RepositorioReservas reservas, RepositorioUnidades unidades,
                                    RepositorioCobrancas cobrancas, Relogio relogio, UnidadeDeTrabalho transacao) {
        return new CancelarReserva(reservas, unidades, cobrancas, relogio, transacao);
    }

    @Bean
    GerarPrestacaoDeContas gerarPrestacaoDeContas(RepositorioCondominios condominios, RepositorioDespesas despesas,
                                                  RepositorioRateios rateios, RepositorioCobrancas cobrancas,
                                                  Relogio relogio) {
        return new GerarPrestacaoDeContas(condominios, despesas, rateios, cobrancas, relogio);
    }
}
