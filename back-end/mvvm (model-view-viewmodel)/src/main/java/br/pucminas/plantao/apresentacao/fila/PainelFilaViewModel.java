package br.pucminas.plantao.apresentacao.fila;

import br.pucminas.plantao.apresentacao.Formatos;
import br.pucminas.plantao.apresentacao.ViewModelAoVivo;
import br.pucminas.plantao.apresentacao.observavel.Comando;
import br.pucminas.plantao.apresentacao.observavel.ListaObservavel;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.dados.SituacaoConsultorio;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.Desfecho;
import br.pucminas.plantao.modelo.entidades.RegrasDeChamada;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import br.pucminas.plantao.modelo.servicos.PoliticaTempoAlvo;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import br.pucminas.plantao.modelo.servicos.ServicoConsultorios;
import br.pucminas.plantao.modelo.servicos.UsuarioAtual;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Section 8.2 and 9.2: the state of one open staff panel. The queue lines, the room cards, the alerts and the
 * counters are properties; the buttons are commands. One instance per open tab, all observing the same model.
 */
public class PainelFilaViewModel extends ViewModelAoVivo {

    private final ConsultasDoPlantao consultas;
    private final ServicoChamadas chamadas;
    private final ServicoConsultorios servicoConsultorios;
    private final ServicoAtendimento atendimentos;
    private final UsuarioAtual usuarioAtual;
    private final PoliticaTempoAlvo politica;
    private final RegrasDeChamada regras;

    private final ListaObservavel<LinhaFilaViewModel> fila = new ListaObservavel<>();
    private final ListaObservavel<ConsultorioViewModel> consultorios = new ListaObservavel<>();
    private final ListaObservavel<AlertaViewModel> alertas = new ListaObservavel<>();
    private final ListaObservavel<LinhaEmergenciaViewModel> salaDeEmergencia = new ListaObservavel<>();
    private final Propriedade<Integer> totalAguardando = new Propriedade<>(0);
    private final Propriedade<String> maiorEspera = new Propriedade<>("—");
    private final Propriedade<Map<Cor, Integer>> contagemPorCor = new Propriedade<>(Map.of());
    private final Propriedade<Cor> filtroCor = new Propriedade<>(null);

    private List<LinhaFilaViewModel> todasAsLinhas = List.of();
    private final Map<UUID, ConsultorioViewModel> cartoes = new HashMap<>();
    private boolean coordenador;

    public PainelFilaViewModel(ConsultasDoPlantao consultas, ServicoChamadas chamadas,
                               ServicoConsultorios servicoConsultorios, ServicoAtendimento atendimentos,
                               UsuarioAtual usuarioAtual, PoliticaTempoAlvo politica, RegrasDeChamada regras,
                               BarramentoEventos barramento, Relogio relogio) {
        super(barramento, relogio);
        this.consultas = consultas;
        this.chamadas = chamadas;
        this.servicoConsultorios = servicoConsultorios;
        this.atendimentos = atendimentos;
        this.usuarioAtual = usuarioAtual;
        this.politica = politica;
        this.regras = regras;
        filtroCor.observar(cor -> aplicarFiltro());
    }

    /** Runs on the screen's own thread, where the signed-in user is known. */
    @Override
    public synchronized void ativar() {
        this.coordenador = usuarioAtual.atual().coordenador();
        super.ativar();
    }

    @Override
    protected boolean acompanhaOTempo() {
        return true;
    }

    @Override
    protected void recarregar() {
        Instant agora = relogio.agora();
        atualizarFila(consultas.filaAtual(), agora);
        atualizarConsultorios(consultas.consultorios(), agora);
        alertas.substituir(consultas.alertasDeReavaliacao().stream().map(item -> alerta(item, agora)).toList());
        salaDeEmergencia.substituir(consultas.salaDeEmergencia().stream()
                .map(e -> new LinhaEmergenciaViewModel(e.atendimentoId(), e.senha(), e.nomeExibicao(),
                        "desde " + Formatos.hora(e.desde(), relogio.fuso())))
                .toList());
    }

    /** Section 9.3: the passage of time only recomputes; it does not ask the model again. */
    @Override
    protected void recalcular(Instant agora) {
        todasAsLinhas.forEach(linha -> linha.recalcular(agora));
        consultorios.itens().forEach(cartao -> cartao.recalcular(agora));
        maiorEspera.definir(textoMaiorEspera(agora));
    }

    /** RN09: the first in line goes to this room. */
    public Comando chamarProximo(UUID consultorioId) {
        return consultorio(consultorioId).chamarProximo();
    }

    /** RN09: someone else from the queue, with the reason. */
    public Comando chamarEspecifico(UUID consultorioId, UUID atendimentoId, String motivo) {
        return Comando.de(() -> executarNoModelo(() -> chamadas.chamarEspecifico(consultorioId, atendimentoId,
                motivo)), consultorio(consultorioId).estadoLivre());
    }

    /** Section 14: the outcome of a red patient. */
    public Comando encerrarEmergencia(UUID atendimentoId, Desfecho desfecho) {
        return Comando.sempre(() -> executarNoModelo(() -> atendimentos.encerrarEmergencia(atendimentoId,
                desfecho)));
    }

    /** RN09: the rooms a patient may be called to right now. */
    public List<ConsultorioViewModel> consultoriosLivres() {
        return consultorios.itens().stream().filter(c -> Boolean.TRUE.equals(c.estadoLivre().get())).toList();
    }

    public ConsultorioViewModel consultorio(UUID consultorioId) {
        return consultorios.itens().stream().filter(c -> c.id().equals(consultorioId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Consultório desconhecido: " + consultorioId));
    }

    private void atualizarFila(List<ItemFila> itens, Instant agora) {
        Map<UUID, LinhaFilaViewModel> existentes = todasAsLinhas.stream()
                .collect(Collectors.toMap(LinhaFilaViewModel::atendimentoId, Function.identity()));
        todasAsLinhas = itens.stream().map(item -> linhaPara(item, existentes)).toList();
        todasAsLinhas.forEach(linha -> linha.recalcular(agora));
        totalAguardando.definir(todasAsLinhas.size());
        contagemPorCor.definir(contarPorCor(todasAsLinhas));
        maiorEspera.definir(textoMaiorEspera(agora));
        aplicarFiltro();
    }

    /** The same line object survives a reload, so only what changed reaches the browser. */
    private LinhaFilaViewModel linhaPara(ItemFila item, Map<UUID, LinhaFilaViewModel> existentes) {
        LinhaFilaViewModel linha = existentes.get(item.atendimentoId());
        if (linha == null) {
            return LinhaFilaViewModel.de(item, politica);
        }
        linha.atualizar(item);
        return linha;
    }

    private void atualizarConsultorios(List<SituacaoConsultorio> situacoes, Instant agora) {
        boolean haPacientes = !todasAsLinhas.isEmpty();
        List<ConsultorioViewModel> atualizados = situacoes.stream().map(situacao -> {
            ConsultorioViewModel cartao = cartoes.computeIfAbsent(situacao.id(), id -> new ConsultorioViewModel(
                    situacao, coordenador, regras, relogio.fuso(), chamadas, servicoConsultorios,
                    this::executarNoModelo));
            cartao.atualizar(situacao, haPacientes, agora);
            return cartao;
        }).toList();
        consultorios.substituir(atualizados);
    }

    private synchronized void aplicarFiltro() {
        Cor cor = filtroCor.get();
        fila.substituir(cor == null ? todasAsLinhas
                : todasAsLinhas.stream().filter(linha -> linha.cor().get() == cor).toList());
    }

    private String textoMaiorEspera(Instant agora) {
        return todasAsLinhas.stream()
                .max(Comparator.comparingInt(linha -> linha.minutosDesdeATriagem(agora)))
                .map(linha -> linha.senha() + " · " + linha.minutosDesdeATriagem(agora) + " min")
                .orElse("—");
    }

    private AlertaViewModel alerta(ItemFila item, Instant agora) {
        long minutos = Duration.between(item.entradaNaCor(), agora).toMinutes();
        String texto = item.cor().rotulo() + " há " + minutos + " min (alvo " + item.cor().tempoAlvoMin()
                + " min): reavaliar";
        return new AlertaViewModel(item.atendimentoId(), item.senha(), item.nomeExibicao(), item.cor(), texto);
    }

    private static Map<Cor, Integer> contarPorCor(List<LinhaFilaViewModel> linhas) {
        Map<Cor, Integer> contagem = new EnumMap<>(Cor.class);
        linhas.forEach(linha -> contagem.merge(linha.cor().get(), 1, Integer::sum));
        return Map.copyOf(contagem);
    }

    public ListaObservavel<LinhaFilaViewModel> fila() {
        return fila;
    }

    public ListaObservavel<ConsultorioViewModel> consultorios() {
        return consultorios;
    }

    public ListaObservavel<AlertaViewModel> alertas() {
        return alertas;
    }

    public ListaObservavel<LinhaEmergenciaViewModel> salaDeEmergencia() {
        return salaDeEmergencia;
    }

    public Propriedade<Integer> totalAguardando() {
        return totalAguardando;
    }

    public Propriedade<String> maiorEspera() {
        return maiorEspera;
    }

    public Propriedade<Map<Cor, Integer>> contagemPorCor() {
        return contagemPorCor;
    }

    public Propriedade<Cor> filtroCor() {
        return filtroCor;
    }

    /** RF11: only the coordinator opens the full history of a visit. */
    public boolean podeVerHistorico() {
        return usuarioAtual.atual().coordenador();
    }
}
