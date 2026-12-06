package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.cep.ResolvedorCep;
import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.CotacaoRepositorio;
import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.LojaRepositorio;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratisRepositorio;
import br.pucminas.despacha.nucleo.dominio.ResultadoPlugin;
import br.pucminas.despacha.nucleo.dominio.StatusResultado;
import br.pucminas.despacha.nucleo.erros.LojaSemTransportadorasException;
import br.pucminas.despacha.nucleo.erros.NenhumaTransportadoraAtendeException;
import br.pucminas.despacha.nucleo.erros.RecursoNaoEncontradoException;
import br.pucminas.despacha.nucleo.plugins.ExecutorPlugins;
import br.pucminas.despacha.nucleo.plugins.PluginCarregado;
import br.pucminas.despacha.nucleo.plugins.PluginDaLoja;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import br.pucminas.despacha.nucleo.plugins.RespostaPlugin;
import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.Local;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.Pacote;
import br.pucminas.despacha.spi.PedidoCotacao;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The stable quote flow (section 8.4): validate, resolve ZIP codes, ask the plugins in parallel,
 * then validate, apply the store's rules, order and tag. It never names a carrier.
 */
public class ServicoCotacao {

    private static final int TAMANHO_MAXIMO_MOTIVO = 255;

    private final LojaRepositorio lojas;
    private final RegraFreteGratisRepositorio regras;
    private final CotacaoRepositorio cotacoes;
    private final RegistroPlugins registro;
    private final ExecutorPlugins executor;
    private final ResolvedorCep resolvedor;
    private final ParametrosCotacao parametros;
    private final Clock relogio;

    private final CalculadoraPeso calculadoraPeso;
    private final ValidadorOpcoes validador = new ValidadorOpcoes();
    private final AplicadorFreteGratis freteGratis = new AplicadorFreteGratis();
    private final OrdenadorOpcoes ordenador = new OrdenadorOpcoes();
    private final MarcadorDestaques destaques = new MarcadorDestaques();

    public ServicoCotacao(LojaRepositorio lojas, RegraFreteGratisRepositorio regras, CotacaoRepositorio cotacoes,
                          RegistroPlugins registro, ExecutorPlugins executor, ResolvedorCep resolvedor,
                          ParametrosCotacao parametros, Clock relogio) {
        this.lojas = lojas;
        this.regras = regras;
        this.cotacoes = cotacoes;
        this.registro = registro;
        this.executor = executor;
        this.resolvedor = resolvedor;
        this.parametros = parametros;
        this.relogio = relogio;
        this.calculadoraPeso = new CalculadoraPeso(parametros);
    }

    public Cotacao cotar(long lojaId, SolicitacaoCotacao solicitacao) {
        Loja loja = lojas.buscar(lojaId).orElseThrow(() -> lojaNaoEncontrada(lojaId));
        PesoCalculado peso = calculadoraPeso.calcular(solicitacao);
        Local origem = resolvedor.resolver(loja.cepOrigem());
        Local destino = resolvedor.resolver(solicitacao.cepDestino());
        List<PluginDaLoja> ativos = registro.ativosDaLoja(lojaId);
        if (ativos.isEmpty()) {
            throw new LojaSemTransportadorasException("A loja %d não tem nenhuma transportadora ativa.".formatted(lojaId));
        }

        Pacote pacote = new Pacote(solicitacao.comprimentoCm(), solicitacao.larguraCm(), solicitacao.alturaCm(),
                solicitacao.pesoRealKg(), peso.pesoTaxadoKg());
        PedidoCotacao pedido = new PedidoCotacao(origem, destino, pacote, solicitacao.valorPedido());
        Apuracao apuracao = apurar(executor.cotar(ativos, pedido));

        List<OpcaoFrete> opcoes = freteGratis.aplicar(apuracao.opcoes(), regras.daLoja(lojaId), solicitacao.valorPedido());
        opcoes = destaques.marcar(ordenador.ordenar(opcoes));

        Instant agora = relogio.instant();
        return cotacoes.salvar(new Cotacao(null, lojaId, origem, destino, pacote, peso.pesoCubadoKg(),
                solicitacao.valorPedido(), agora, agora.plus(parametros.validade()), opcoes, apuracao.resultados()));
    }

    public Cotacao buscar(long id) {
        return cotacoes.buscar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cotação %d não encontrada.".formatted(id)));
    }

    /** Turns each plugin's answer into a recorded result and its valid options (RN09, RN12, RN16). */
    private Apuracao apurar(List<RespostaPlugin> respostas) {
        List<OpcaoFrete> opcoes = new ArrayList<>();
        List<ResultadoPlugin> resultados = new ArrayList<>();
        for (RespostaPlugin resposta : respostas) {
            PluginCarregado plugin = resposta.plugin();
            ResultadoPlugin resultado = switch (resposta.resultado()) {
                case Atende atende -> {
                    List<OpcaoFrete> validas = validador.validar(plugin.id(), plugin.nome(), atende.opcoes());
                    opcoes.addAll(validas);
                    yield validas.isEmpty()
                            ? resultado(resposta, StatusResultado.FALHOU,
                                    plugin.nome() + " devolveu uma resposta inválida e ficou fora desta cotação.")
                            : resultado(resposta, StatusResultado.ATENDE, null);
                }
                case NaoAtende naoAtende -> resultado(resposta, StatusResultado.NAO_ATENDE, motivo(naoAtende));
                case null -> resultado(resposta, resposta.status(), aviso(plugin.nome(), resposta.status()));
            };
            resultados.add(resultado);
        }
        if (opcoes.isEmpty()) {
            throw new NenhumaTransportadoraAtendeException(motivos(respostas, resultados));
        }
        return new Apuracao(opcoes, resultados);
    }

    private static ResultadoPlugin resultado(RespostaPlugin resposta, StatusResultado status, String motivo) {
        return new ResultadoPlugin(resposta.plugin().id(), status, motivo, resposta.duracaoMs());
    }

    private static String motivo(NaoAtende naoAtende) {
        String motivo = naoAtende.motivo() == null || naoAtende.motivo().isBlank() ? "Não atende" : naoAtende.motivo().strip();
        return motivo.length() <= TAMANHO_MAXIMO_MOTIVO ? motivo : motivo.substring(0, TAMANHO_MAXIMO_MOTIVO);
    }

    private static String aviso(String transportadora, StatusResultado status) {
        return switch (status) {
            case TEMPO_ESGOTADO -> transportadora + " não respondeu a tempo e ficou fora desta cotação.";
            case SUSPENSO -> transportadora + " está suspensa por falhas seguidas e ficou fora desta cotação.";
            default -> transportadora + " falhou e ficou fora desta cotação.";
        };
    }

    private static List<String> motivos(List<RespostaPlugin> respostas, List<ResultadoPlugin> resultados) {
        List<String> motivos = new ArrayList<>();
        for (int i = 0; i < respostas.size(); i++) {
            motivos.add(respostas.get(i).plugin().nome() + ": " + resultados.get(i).motivo());
        }
        return motivos;
    }

    private static RecursoNaoEncontradoException lojaNaoEncontrada(long lojaId) {
        return new RecursoNaoEncontradoException("Loja %d não encontrada.".formatted(lojaId));
    }

    private record Apuracao(List<OpcaoFrete> opcoes, List<ResultadoPlugin> resultados) {
    }
}
