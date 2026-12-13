package br.pucminas.plantao.modelo.entidades;

import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import br.pucminas.plantao.modelo.excecoes.TransicaoInvalidaException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.AGUARDANDO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.AGUARDANDO_TRIAGEM;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.CHAMADO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.EM_ATENDIMENTO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.ENCERRADO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.EVASAO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.SALA_DE_EMERGENCIA;

/**
 * One visit to the unit, from arrival to the end. Every change of state of section 14 is a method here, which
 * refuses the changes the diagram does not allow.
 */
@Entity
@Table(name = "atendimento")
public class Atendimento {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id")
    private Paciente paciente;

    private String senha;

    private LocalDate dataPlantao;

    private Instant chegada;

    @Enumerated(EnumType.STRING)
    private Cor cor;

    private Instant entradaNaCor;

    @Enumerated(EnumType.STRING)
    private StatusAtendimento status;

    private UUID consultorioId;

    private Instant chamadoEm;

    private Instant ultimaChamadaEm;

    @Column(name = "tentativas_chamada")
    private int tentativasDeChamada;

    private Instant reavaliadoEm;

    @Enumerated(EnumType.STRING)
    private Desfecho desfecho;

    private Instant encerradoEm;

    @Version
    private long versao;

    @OneToOne(mappedBy = "atendimento", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Triagem triagem;

    @OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL)
    @OrderBy("em")
    private List<Reclassificacao> reclassificacoes = new ArrayList<>();

    protected Atendimento() {
    }

    /** RF01: the reception registers the arrival and the patient receives a ticket. */
    public static Atendimento chegada(Paciente paciente, String senha, LocalDate dataPlantao, Instant agora) {
        Atendimento atendimento = new Atendimento();
        atendimento.id = UUID.randomUUID();
        atendimento.paciente = paciente;
        atendimento.senha = senha;
        atendimento.dataPlantao = dataPlantao;
        atendimento.chegada = agora;
        atendimento.status = AGUARDANDO_TRIAGEM;
        return atendimento;
    }

    /** RF02 and RN02: the colour starts counting now; red goes straight to the emergency room. */
    public void classificar(Triagem novaTriagem, Instant agora) {
        exigirStatus("classificar", AGUARDANDO_TRIAGEM);
        this.triagem = novaTriagem;
        novaTriagem.pertencerA(this);
        this.cor = novaTriagem.getCor();
        this.entradaNaCor = agora;
        this.status = cor == Cor.VERMELHO ? SALA_DE_EMERGENCIA : AGUARDANDO;
    }

    /**
     * RN06, RN07 and RN08. A more serious colour restarts the clock with the new target; a less serious one keeps
     * the original place in the queue; red leaves the queue. Keeping the colour records the reassessment.
     */
    public Reclassificacao reclassificar(Cor nova, String justificativa, String enfermeiro, Instant agora) {
        exigirStatus("reclassificar", AGUARDANDO);
        if (justificativa == null || justificativa.isBlank()) {
            throw new RegraNegocioException("A reclassificação exige justificativa");
        }
        Reclassificacao registro = new Reclassificacao(this, cor, nova, justificativa.trim(), enfermeiro, agora);
        reclassificacoes.add(registro);
        if (nova.maisGraveQue(cor)) {
            this.entradaNaCor = agora;
        }
        this.cor = nova;
        this.reavaliadoEm = agora;
        if (nova == Cor.VERMELHO) {
            this.status = SALA_DE_EMERGENCIA;
        }
        return registro;
    }

    /** RN09: the patient is called to a free room, which becomes busy. */
    public void chamar(Consultorio consultorio, Instant agora) {
        exigirStatus("chamar", AGUARDANDO);
        consultorio.ocupar(id);
        this.status = CHAMADO;
        this.consultorioId = consultorio.getId();
        this.chamadoEm = agora;
        this.ultimaChamadaEm = agora;
        this.tentativasDeChamada = 1;
    }

    /** RN10: a new call, at least the interval after the previous one, up to the maximum. */
    public void chamarNovamente(Instant agora, RegrasDeChamada regras) {
        exigirStatus("chamar novamente", CHAMADO);
        if (tentativasDeChamada >= regras.chamadasMaximas()) {
            throw new RegraNegocioException("O paciente já foi chamado " + tentativasDeChamada + " vezes");
        }
        exigirIntervaloDesdeUltimaChamada(agora, regras.intervalo());
        this.tentativasDeChamada++;
        this.ultimaChamadaEm = agora;
    }

    public void registrarComparecimento() {
        exigirStatus("registrar o comparecimento", CHAMADO);
        this.status = EM_ATENDIMENTO;
    }

    /** RN10: after the last call and one more interval without the patient, the visit counts as walked out. */
    public void registrarNaoComparecimento(Instant agora, RegrasDeChamada regras) {
        exigirStatus("registrar o não comparecimento", CHAMADO);
        if (tentativasDeChamada < regras.chamadasMaximas()) {
            throw new RegraNegocioException("Chame o paciente " + regras.chamadasMaximas()
                    + " vezes antes de registrar a evasão (chamadas até agora: " + tentativasDeChamada + ")");
        }
        exigirIntervaloDesdeUltimaChamada(agora, regras.intervalo());
        terminar(EVASAO, Desfecho.EVASAO, agora);
    }

    /** RF07: discharge, admission or transfer after the consultation or the emergency room. */
    public void encerrar(Desfecho comDesfecho, Instant agora) {
        if (comDesfecho == Desfecho.EVASAO) {
            exigirStatus("registrar a evasão", AGUARDANDO_TRIAGEM, AGUARDANDO);
            terminar(EVASAO, Desfecho.EVASAO, agora);
            return;
        }
        exigirStatus("encerrar", EM_ATENDIMENTO, SALA_DE_EMERGENCIA);
        terminar(ENCERRADO, comDesfecho, agora);
    }

    public long minutosNaCor(Instant agora) {
        return Duration.between(entradaNaCor, agora).toMinutes();
    }

    /** RN04: past the target of the current colour, counted in whole minutes. */
    public boolean foraDoTempoAlvo(Instant agora) {
        return cor != null && entradaNaCor != null && minutosNaCor(agora) > cor.tempoAlvoMin();
    }

    /** The instant the visit crossed (or will cross) the target of its current colour. */
    public Instant estouroDoTempoAlvo() {
        return entradaNaCor.plus(Duration.ofMinutes(cor.tempoAlvoMin() + 1L));
    }

    private void terminar(StatusAtendimento novoStatus, Desfecho comDesfecho, Instant agora) {
        this.status = novoStatus;
        this.desfecho = comDesfecho;
        this.encerradoEm = agora;
    }

    private void exigirIntervaloDesdeUltimaChamada(Instant agora, Duration intervalo) {
        Instant liberadoEm = ultimaChamadaEm.plus(intervalo);
        if (agora.isBefore(liberadoEm)) {
            long segundos = Duration.between(agora, liberadoEm).toSeconds();
            throw new RegraNegocioException("Aguarde " + segundos + " s desde a última chamada");
        }
    }

    private void exigirStatus(String acao, StatusAtendimento... permitidos) {
        if (!Arrays.asList(permitidos).contains(status)) {
            throw new TransicaoInvalidaException("Não é possível " + acao + " a senha " + senha
                    + " no estado " + status);
        }
    }

    public UUID getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public String getSenha() {
        return senha;
    }

    public LocalDate getDataPlantao() {
        return dataPlantao;
    }

    public Instant getChegada() {
        return chegada;
    }

    public Cor getCor() {
        return cor;
    }

    public Instant getEntradaNaCor() {
        return entradaNaCor;
    }

    public StatusAtendimento getStatus() {
        return status;
    }

    public UUID getConsultorioId() {
        return consultorioId;
    }

    public Instant getChamadoEm() {
        return chamadoEm;
    }

    public Instant getUltimaChamadaEm() {
        return ultimaChamadaEm;
    }

    public int getTentativasDeChamada() {
        return tentativasDeChamada;
    }

    public Instant getReavaliadoEm() {
        return reavaliadoEm;
    }

    public Desfecho getDesfecho() {
        return desfecho;
    }

    public Instant getEncerradoEm() {
        return encerradoEm;
    }

    public Triagem getTriagem() {
        return triagem;
    }

    public List<Reclassificacao> getReclassificacoes() {
        return List.copyOf(reclassificacoes);
    }
}
