package br.pucminas.plantao.apresentacao.fila;

import br.pucminas.plantao.apresentacao.Formatos;
import br.pucminas.plantao.apresentacao.observavel.Comando;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.PacienteNoConsultorio;
import br.pucminas.plantao.modelo.dados.SituacaoConsultorio;
import br.pucminas.plantao.modelo.entidades.Desfecho;
import br.pucminas.plantao.modelo.entidades.EstadoConsultorio;
import br.pucminas.plantao.modelo.entidades.RegrasDeChamada;
import br.pucminas.plantao.modelo.entidades.StatusAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import br.pucminas.plantao.modelo.servicos.ServicoConsultorios;

import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static br.pucminas.plantao.modelo.entidades.EstadoConsultorio.DESLOCADO;
import static br.pucminas.plantao.modelo.entidades.EstadoConsultorio.FECHADO;
import static br.pucminas.plantao.modelo.entidades.EstadoConsultorio.LIVRE;

/**
 * One room card of the panel. It knows when each button may be pressed (RN09 to RN11) so the View only binds:
 * "call next" needs a free room and someone in the queue; "call again" waits the interval since the last call.
 */
public final class ConsultorioViewModel {

    private final UUID id;
    private final String nome;
    private final RegrasDeChamada regras;
    private final ZoneId fuso;

    private final Propriedade<EstadoConsultorio> estado = new Propriedade<>(FECHADO);
    private final Propriedade<String> textoEstado = new Propriedade<>("");
    private final Propriedade<String> pacienteAtual = new Propriedade<>("");
    private final Propriedade<String> desde = new Propriedade<>("");
    private final Propriedade<Boolean> aguardandoPaciente = new Propriedade<>(false);
    private final Propriedade<Boolean> emAtendimento = new Propriedade<>(false);
    private final Propriedade<Boolean> filaTemPacientes = new Propriedade<>(false);
    private final Propriedade<Boolean> podeChamarNovamente = new Propriedade<>(false);
    private final Propriedade<Boolean> podeRegistrarEvasao = new Propriedade<>(false);
    private final Propriedade<Boolean> podeChamar;
    private final Propriedade<Boolean> estadoLivre;
    private final boolean gerencia;

    private final Comando chamarProximo;
    private final Comando chamarNovamente;
    private final Comando registrarComparecimento;
    private final Comando registrarNaoComparecimento;
    private final Map<Desfecho, Comando> encerrar = new EnumMap<>(Desfecho.class);
    private final Comando abrir;
    private final Comando fechar;
    private final Comando deslocar;
    private final Comando retornar;

    private volatile PacienteNoConsultorio paciente;

    ConsultorioViewModel(SituacaoConsultorio situacao, boolean gerencia, RegrasDeChamada regras, ZoneId fuso,
                         ServicoChamadas chamadas, ServicoConsultorios consultorios,
                         Consumer<Runnable> executarNoModelo) {
        this.id = situacao.id();
        this.nome = situacao.nome();
        this.regras = regras;
        this.fuso = fuso;
        this.gerencia = gerencia;
        this.podeChamar = Propriedade.calculada(() -> estado.get() == LIVRE && filaTemPacientes.get(),
                estado, filaTemPacientes);
        this.estadoLivre = Propriedade.calculada(() -> estado.get() == LIVRE, estado);

        this.chamarProximo = Comando.de(() -> executarNoModelo.accept(() -> chamadas.chamarProximo(id)),
                podeChamar);
        this.chamarNovamente = Comando.de(() -> executarNoModelo.accept(() -> chamadas.chamarNovamente(id)),
                podeChamarNovamente);
        this.registrarComparecimento = Comando.de(
                () -> executarNoModelo.accept(() -> chamadas.registrarComparecimento(id)), aguardandoPaciente);
        this.registrarNaoComparecimento = Comando.de(
                () -> executarNoModelo.accept(() -> chamadas.registrarNaoComparecimento(id)), podeRegistrarEvasao);
        for (Desfecho desfecho : new Desfecho[]{Desfecho.ALTA, Desfecho.INTERNACAO, Desfecho.TRANSFERENCIA}) {
            encerrar.put(desfecho, Comando.de(
                    () -> executarNoModelo.accept(() -> chamadas.encerrar(id, desfecho)), emAtendimento));
        }
        this.abrir = comandoDeGestao(executarNoModelo, () -> consultorios.abrir(id), FECHADO);
        this.fechar = comandoDeGestao(executarNoModelo, () -> consultorios.fechar(id), LIVRE);
        this.deslocar = comandoDeGestao(executarNoModelo, () -> consultorios.deslocar(id), LIVRE);
        this.retornar = comandoDeGestao(executarNoModelo, () -> consultorios.retornar(id), DESLOCADO);
    }

    void atualizar(SituacaoConsultorio situacao, boolean haPacientesNaFila, Instant agora) {
        this.paciente = situacao.paciente();
        estado.definir(situacao.estado());
        filaTemPacientes.definir(haPacientesNaFila);
        aguardandoPaciente.definir(paciente != null && paciente.status() == StatusAtendimento.CHAMADO);
        emAtendimento.definir(paciente != null && paciente.status() == StatusAtendimento.EM_ATENDIMENTO);
        pacienteAtual.definir(paciente == null ? "" : paciente.senha() + " · " + paciente.nomeExibicao());
        textoEstado.definir(textoDoEstado(situacao.estado()));
        recalcular(agora);
    }

    /** RN10: the interval since the last call opens "call again" and, after the last call, "walked out". */
    void recalcular(Instant agora) {
        PacienteNoConsultorio atual = paciente;
        boolean chamado = atual != null && atual.status() == StatusAtendimento.CHAMADO;
        boolean intervaloCumprido = chamado && !agora.isBefore(atual.ultimaChamadaEm().plus(regras.intervalo()));
        int tentativas = chamado ? atual.tentativas() : 0;
        podeChamarNovamente.definir(intervaloCumprido && tentativas < regras.chamadasMaximas());
        podeRegistrarEvasao.definir(intervaloCumprido && tentativas >= regras.chamadasMaximas());
        desde.definir(textoDesde(atual));
    }

    private String textoDoEstado(EstadoConsultorio atual) {
        if (atual == EstadoConsultorio.OCUPADO && paciente != null) {
            return paciente.status() == StatusAtendimento.CHAMADO ? "Chamando" : "Em atendimento";
        }
        return atual.rotulo();
    }

    private String textoDesde(PacienteNoConsultorio atual) {
        if (atual == null) {
            return "";
        }
        if (atual.status() == StatusAtendimento.CHAMADO) {
            return atual.tentativas() + "ª chamada às " + Formatos.hora(atual.ultimaChamadaEm(), fuso);
        }
        return "desde " + Formatos.hora(atual.chamadoEm(), fuso);
    }

    private Comando comandoDeGestao(Consumer<Runnable> executarNoModelo, Runnable acao,
                                    EstadoConsultorio estadoExigido) {
        Propriedade<Boolean> habilitado = Propriedade.calculada(
                () -> gerencia && estado.get() == estadoExigido, estado);
        return Comando.de(() -> executarNoModelo.accept(acao), habilitado);
    }

    public UUID id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    /** Only the coordinator sees the buttons that open, close and move rooms. */
    public boolean gerencia() {
        return gerencia;
    }

    public Propriedade<EstadoConsultorio> estado() {
        return estado;
    }

    public Propriedade<String> textoEstado() {
        return textoEstado;
    }

    public Propriedade<String> pacienteAtual() {
        return pacienteAtual;
    }

    public Propriedade<String> desde() {
        return desde;
    }

    public Propriedade<Boolean> podeChamar() {
        return podeChamar;
    }

    public Propriedade<Boolean> estadoLivre() {
        return estadoLivre;
    }

    public Propriedade<Boolean> aguardandoPaciente() {
        return aguardandoPaciente;
    }

    public Propriedade<Boolean> emAtendimento() {
        return emAtendimento;
    }

    public Comando chamarProximo() {
        return chamarProximo;
    }

    public Comando chamarNovamente() {
        return chamarNovamente;
    }

    public Comando registrarComparecimento() {
        return registrarComparecimento;
    }

    public Comando registrarNaoComparecimento() {
        return registrarNaoComparecimento;
    }

    public Comando encerrar(Desfecho desfecho) {
        return encerrar.get(desfecho);
    }

    public Comando abrir() {
        return abrir;
    }

    public Comando fechar() {
        return fechar;
    }

    public Comando deslocar() {
        return deslocar;
    }

    public Comando retornar() {
        return retornar;
    }
}
