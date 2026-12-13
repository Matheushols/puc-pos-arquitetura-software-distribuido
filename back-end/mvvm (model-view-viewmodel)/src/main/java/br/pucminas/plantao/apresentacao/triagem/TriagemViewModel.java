package br.pucminas.plantao.apresentacao.triagem;

import br.pucminas.plantao.apresentacao.Formatos;
import br.pucminas.plantao.apresentacao.ViewModelAoVivo;
import br.pucminas.plantao.apresentacao.fila.AlertaViewModel;
import br.pucminas.plantao.apresentacao.observavel.Comando;
import br.pucminas.plantao.apresentacao.observavel.ListaObservavel;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.DadosTriagem;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;
import br.pucminas.plantao.modelo.entidades.SinaisVitais.Faixa;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * RF02, RF03 and section 17: the triage form. The validation lives here, as properties: the {@code erros} map says
 * what to show beside each field, and the commands are enabled only when the form can be sent.
 */
public class TriagemViewModel extends ViewModelAoVivo {

    public static final String QUEIXA = "queixa";
    public static final String COR = "cor";
    public static final String PA_SISTOLICA = "paSistolica";
    public static final String PA_DIASTOLICA = "paDiastolica";
    public static final String FREQUENCIA_CARDIACA = "frequenciaCardiaca";
    public static final String SATURACAO = "saturacao";
    public static final String TEMPERATURA = "temperatura";
    public static final String DOR = "dor";
    public static final String JUSTIFICATIVA = "justificativa";

    private final ConsultasDoPlantao consultas;
    private final ServicoAtendimento servico;

    private final ListaObservavel<PacienteParaTriagem> aguardandoTriagem = new ListaObservavel<>();
    private final ListaObservavel<PacienteParaTriagem> naFila = new ListaObservavel<>();
    private final ListaObservavel<AlertaViewModel> alertas = new ListaObservavel<>();

    private final Propriedade<ModoTriagem> modo = new Propriedade<>(ModoTriagem.NENHUM);
    private final Propriedade<String> selecionado = new Propriedade<>("");
    // The patient this screen is sending to the model: its own event must not look like another screen's work.
    private volatile UUID emEnvio;
    private final Propriedade<Cor> corAtual = new Propriedade<>(null);
    private final Propriedade<String> queixa = new Propriedade<>("");
    private final Propriedade<Cor> corEscolhida = new Propriedade<>(null);
    private final Propriedade<Integer> paSistolica = new Propriedade<>(null);
    private final Propriedade<Integer> paDiastolica = new Propriedade<>(null);
    private final Propriedade<Integer> frequenciaCardiaca = new Propriedade<>(null);
    private final Propriedade<Integer> saturacao = new Propriedade<>(null);
    private final Propriedade<Double> temperatura = new Propriedade<>(null);
    private final Propriedade<Integer> dor = new Propriedade<>(null);
    private final Propriedade<String> justificativa = new Propriedade<>("");
    private final Propriedade<Boolean> exigeJustificativa = new Propriedade<>(false);
    private final Propriedade<Map<String, String>> erros = new Propriedade<>(Map.of());
    private final Propriedade<Boolean> podeClassificar = new Propriedade<>(false);
    private final Propriedade<Boolean> podeReclassificar = new Propriedade<>(false);
    private final Propriedade<Boolean> emClassificacao =
            Propriedade.calculada(() -> modo.get() == ModoTriagem.CLASSIFICAR, modo);
    private final Propriedade<Boolean> emReclassificacao =
            Propriedade.calculada(() -> modo.get() == ModoTriagem.RECLASSIFICAR, modo);
    private final Propriedade<Boolean> comSelecao =
            Propriedade.calculada(() -> modo.get() != ModoTriagem.NENHUM, modo);

    private final Comando classificar;
    private final Comando reclassificar;
    private final Set<String> tocados = new HashSet<>();
    private List<ItemFila> itensDaFila = List.of();
    private UUID atendimentoSelecionado;

    public TriagemViewModel(ConsultasDoPlantao consultas, ServicoAtendimento servico, BarramentoEventos barramento,
                            Relogio relogio) {
        super(barramento, relogio);
        this.consultas = consultas;
        this.servico = servico;
        this.classificar = Comando.de(this::enviarClassificacao, podeClassificar);
        this.reclassificar = Comando.de(this::enviarReclassificacao, podeReclassificar);
        observarCampo(QUEIXA, queixa);
        observarCampo(COR, corEscolhida);
        observarCampo(PA_SISTOLICA, paSistolica);
        observarCampo(PA_DIASTOLICA, paDiastolica);
        observarCampo(FREQUENCIA_CARDIACA, frequenciaCardiaca);
        observarCampo(SATURACAO, saturacao);
        observarCampo(TEMPERATURA, temperatura);
        observarCampo(DOR, dor);
        observarCampo(JUSTIFICATIVA, justificativa);
    }

    @Override
    protected boolean acompanhaOTempo() {
        return true;
    }

    @Override
    protected void recarregar() {
        Instant agora = relogio.agora();
        aguardandoTriagem.substituir(consultas.aguardandoTriagem().stream()
                .map(item -> new PacienteParaTriagem(item.atendimentoId(), item.senha(), item.nomeExibicao(),
                        "chegou às " + Formatos.hora(item.chegada(), relogio.fuso())))
                .toList());
        itensDaFila = consultas.filaAtual();
        recalcular(agora);
        alertas.substituir(consultas.alertasDeReavaliacao().stream()
                .map(item -> new AlertaViewModel(item.atendimentoId(), item.senha(), item.nomeExibicao(),
                        item.cor(), item.cor().rotulo() + " há " + minutos(item, agora) + " min (alvo "
                        + item.cor().tempoAlvoMin() + " min)"))
                .toList());
        desfazerSelecaoQueSumiu();
    }

    @Override
    protected void recalcular(Instant agora) {
        naFila.substituir(itensDaFila.stream()
                .map(item -> new PacienteParaTriagem(item.atendimentoId(), item.senha(), item.nomeExibicao(),
                        item.cor().rotulo() + " · " + minutos(item, agora) + " min / alvo "
                                + item.cor().tempoAlvoMin() + " min"))
                .toList());
    }

    /** Picking a patient waiting for triage classifies; picking one in the queue reclassifies (RN06). */
    public synchronized void selecionar(UUID atendimentoId) {
        limparFormulario();
        Optional<PacienteParaTriagem> paraClassificar = procurar(aguardandoTriagem, atendimentoId);
        Optional<ItemFila> naFilaAgora = itensDaFila.stream()
                .filter(item -> item.atendimentoId().equals(atendimentoId)).findFirst();
        if (paraClassificar.isPresent()) {
            selecionarPara(ModoTriagem.CLASSIFICAR, atendimentoId, paraClassificar.get().rotulo(), null);
        } else if (naFilaAgora.isPresent()) {
            ItemFila item = naFilaAgora.get();
            selecionarPara(ModoTriagem.RECLASSIFICAR, atendimentoId, item.senha() + " · " + item.nomeExibicao(),
                    item.cor());
            queixa.definir(item.queixa());
            corEscolhida.definir(item.cor());
        }
    }

    public synchronized void cancelar() {
        limparFormulario();
        modo.definir(ModoTriagem.NENHUM);
        selecionado.definir("");
        atendimentoSelecionado = null;
        corAtual.definir(null);
        validar();
    }

    private void selecionarPara(ModoTriagem novoModo, UUID atendimentoId, String rotulo, Cor cor) {
        atendimentoSelecionado = atendimentoId;
        selecionado.definir(rotulo);
        corAtual.definir(cor);
        modo.definir(novoModo);
        exigeJustificativa.definir(novoModo == ModoTriagem.RECLASSIFICAR);
        validar();
    }

    private void enviarClassificacao() {
        UUID atendimentoId = atendimentoSelecionado;
        DadosTriagem dados = new DadosTriagem(queixa.get(), sinais(), corEscolhida.get());
        enviar(atendimentoId, () -> servico.classificar(atendimentoId, dados));
    }

    private void enviarReclassificacao() {
        UUID atendimentoId = atendimentoSelecionado;
        Cor nova = corEscolhida.get();
        String texto = justificativa.get();
        enviar(atendimentoId, () -> servico.reclassificar(atendimentoId, nova, texto));
    }

    private void enviar(UUID atendimentoId, Runnable acao) {
        emEnvio = atendimentoId;
        try {
            if (executarNoModelo(acao)) {
                cancelar();
            }
        } finally {
            emEnvio = null;
        }
    }

    private synchronized void validar() {
        Map<String, String> encontrados = new LinkedHashMap<>();
        ModoTriagem atual = modo.get();
        if (atual == ModoTriagem.CLASSIFICAR) {
            exigirTexto(encontrados, QUEIXA, queixa, "Informe a queixa principal");
            if (corEscolhida.get() == null && tocados.contains(COR)) {
                encontrados.put(COR, "Escolha a cor");
            }
            validarFaixa(encontrados, PA_SISTOLICA, paSistolica.get(), SinaisVitais.PRESSAO_SISTOLICA);
            validarFaixa(encontrados, PA_DIASTOLICA, paDiastolica.get(), SinaisVitais.PRESSAO_DIASTOLICA);
            validarFaixa(encontrados, FREQUENCIA_CARDIACA, frequenciaCardiaca.get(), SinaisVitais.FREQUENCIA_CARDIACA);
            validarFaixa(encontrados, SATURACAO, saturacao.get(), SinaisVitais.SATURACAO);
            validarFaixa(encontrados, TEMPERATURA, temperatura.get(), SinaisVitais.TEMPERATURA);
            validarFaixa(encontrados, DOR, dor.get(), SinaisVitais.DOR);
        }
        if (atual == ModoTriagem.RECLASSIFICAR && corEscolhida.get() != null && vazio(justificativa.get())) {
            encontrados.put(JUSTIFICATIVA, "Informe a justificativa da reclassificação");
        }
        erros.definir(Map.copyOf(encontrados));
        podeClassificar.definir(atual == ModoTriagem.CLASSIFICAR && encontrados.isEmpty()
                && !vazio(queixa.get()) && corEscolhida.get() != null);
        podeReclassificar.definir(atual == ModoTriagem.RECLASSIFICAR && encontrados.isEmpty()
                && corEscolhida.get() != null);
    }

    private void exigirTexto(Map<String, String> encontrados, String campo, Propriedade<String> valor,
                             String mensagem) {
        if (vazio(valor.get()) && tocados.contains(campo)) {
            encontrados.put(campo, mensagem);
        }
    }

    private static void validarFaixa(Map<String, String> encontrados, String campo, Number valor, Faixa faixa) {
        if (valor != null && !faixa.contem(valor)) {
            encontrados.put(campo, "Valor inválido (de " + faixa.minimo() + " a " + faixa.maximo() + ")");
        }
    }

    private SinaisVitais sinais() {
        Double celsius = temperatura.get();
        return new SinaisVitais(paSistolica.get(), paDiastolica.get(), frequenciaCardiaca.get(), saturacao.get(),
                celsius == null ? null : BigDecimal.valueOf(celsius).setScale(1, RoundingMode.HALF_UP),
                dor.get());
    }

    private void limparFormulario() {
        tocados.clear();
        queixa.definir("");
        corEscolhida.definir(null);
        paSistolica.definir(null);
        paDiastolica.definir(null);
        frequenciaCardiaca.definir(null);
        saturacao.definir(null);
        temperatura.definir(null);
        dor.definir(null);
        justificativa.definir("");
        exigeJustificativa.definir(false);
        tocados.clear();
    }

    private void desfazerSelecaoQueSumiu() {
        if (atendimentoSelecionado == null || atendimentoSelecionado.equals(emEnvio)) {
            return;
        }
        boolean aindaDisponivel = modo.get() == ModoTriagem.CLASSIFICAR
                ? procurar(aguardandoTriagem, atendimentoSelecionado).isPresent()
                : itensDaFila.stream().anyMatch(item -> item.atendimentoId().equals(atendimentoSelecionado));
        if (!aindaDisponivel) {
            String rotulo = selecionado.get();
            cancelar();
            aviso().definir(rotulo + " não está mais disponível: outra tela já tratou este paciente");
        }
    }

    private <T> void observarCampo(String campo, Propriedade<T> propriedade) {
        propriedade.observar(valor -> {
            tocados.add(campo);
            validar();
        });
    }

    private static Optional<PacienteParaTriagem> procurar(ListaObservavel<PacienteParaTriagem> lista, UUID id) {
        return lista.itens().stream().filter(p -> p.atendimentoId().equals(id)).findFirst();
    }

    private static long minutos(ItemFila item, Instant agora) {
        return Duration.between(item.entradaNaCor(), agora).toMinutes();
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }

    public ListaObservavel<PacienteParaTriagem> aguardandoTriagem() {
        return aguardandoTriagem;
    }

    public ListaObservavel<PacienteParaTriagem> naFila() {
        return naFila;
    }

    public ListaObservavel<AlertaViewModel> alertas() {
        return alertas;
    }

    public Propriedade<ModoTriagem> modo() {
        return modo;
    }

    public Propriedade<String> selecionado() {
        return selecionado;
    }

    public Propriedade<Cor> corAtual() {
        return corAtual;
    }

    public Propriedade<String> queixa() {
        return queixa;
    }

    public Propriedade<Cor> corEscolhida() {
        return corEscolhida;
    }

    public Propriedade<Integer> paSistolica() {
        return paSistolica;
    }

    public Propriedade<Integer> paDiastolica() {
        return paDiastolica;
    }

    public Propriedade<Integer> frequenciaCardiaca() {
        return frequenciaCardiaca;
    }

    public Propriedade<Integer> saturacao() {
        return saturacao;
    }

    public Propriedade<Double> temperatura() {
        return temperatura;
    }

    public Propriedade<Integer> dor() {
        return dor;
    }

    public Propriedade<String> justificativa() {
        return justificativa;
    }

    public Propriedade<Boolean> exigeJustificativa() {
        return exigeJustificativa;
    }

    public Propriedade<Map<String, String>> erros() {
        return erros;
    }

    public Propriedade<Boolean> emClassificacao() {
        return emClassificacao;
    }

    public Propriedade<Boolean> emReclassificacao() {
        return emReclassificacao;
    }

    public Propriedade<Boolean> comSelecao() {
        return comSelecao;
    }

    public Comando classificar() {
        return classificar;
    }

    public Comando reclassificar() {
        return reclassificar;
    }
}
