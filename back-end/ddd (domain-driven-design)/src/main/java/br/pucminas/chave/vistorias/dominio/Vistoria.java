package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.linguagem.vistorias.ReparoMantidoAposContestacao;
import br.pucminas.chave.linguagem.vistorias.VistoriaDeSaidaConcluida;
import br.pucminas.chave.linguagem.vistorias.VistoriaDeSaidaConcluida.ReparoApurado;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Section 10.6: the state of the home at the entry or at the exit. The exit inspection notes repairs by comparing
 * item by item with the entry one (RN-V02); the tenant may dispute a repair within 5 days and before the inspection
 * is concluded, and a disputed repair stays out of the settlement until it is resolved (RN-V03).
 */
@AggregateRoot
public class Vistoria {

    @Identity
    private final VistoriaId id;
    private final ContratoId contratoId;
    private final TipoVistoria tipo;
    private final PessoaId inquilino;
    private final LocalDate agendadaPara;
    private final List<Ambiente> ambientes;
    private final List<Reparo> reparos;
    private StatusVistoria status;
    private String vistoriador;
    private Instant concluidaEm;
    private final long versao;

    private Vistoria(VistoriaId id, ContratoId contratoId, TipoVistoria tipo, PessoaId inquilino,
                     LocalDate agendadaPara, List<Ambiente> ambientes, List<Reparo> reparos, StatusVistoria status,
                     String vistoriador, Instant concluidaEm, long versao) {
        this.id = id;
        this.contratoId = contratoId;
        this.tipo = tipo;
        this.inquilino = inquilino;
        this.agendadaPara = agendadaPara;
        this.ambientes = new ArrayList<>(ambientes);
        this.reparos = new ArrayList<>(reparos);
        this.status = status;
        this.vistoriador = vistoriador;
        this.concluidaEm = concluidaEm;
        this.versao = versao;
    }

    /** RN-V01: on the day before the keys are handed over. */
    public static Vistoria agendarEntrada(ContratoId contratoId, PessoaId inquilino, LocalDate inicioDoContrato) {
        return new Vistoria(VistoriaId.novo(), contratoId, TipoVistoria.ENTRADA, inquilino,
                inicioDoContrato.minusDays(1), List.of(), List.of(), StatusVistoria.AGENDADA, null, null, 0);
    }

    /** On the move-out day. */
    public static Vistoria agendarSaida(ContratoId contratoId, PessoaId inquilino, LocalDate devolucao) {
        return new Vistoria(VistoriaId.novo(), contratoId, TipoVistoria.SAIDA, inquilino, devolucao, List.of(),
                List.of(), StatusVistoria.AGENDADA, null, null, 0);
    }

    public static Vistoria reconstituir(VistoriaId id, ContratoId contratoId, TipoVistoria tipo, PessoaId inquilino,
                                        LocalDate agendadaPara, List<Ambiente> ambientes, List<Reparo> reparos,
                                        StatusVistoria status, String vistoriador, Instant concluidaEm,
                                        long versao) {
        return new Vistoria(id, contratoId, tipo, inquilino, agendadaPara, ambientes, reparos, status, vistoriador,
                concluidaEm, versao);
    }

    /** RN-V02: a repair only for an item worse than at the entry, beyond natural wear. */
    public Reparo apontarReparo(Vistoria entrada, String ambiente, String item, EstadoItem estadoNaSaida,
                                String descricao, Dinheiro orcamento, Instant agora) {
        exigirAberta();
        if (tipo != TipoVistoria.SAIDA) throw new IllegalArgumentException("Reparos são apontados na saída");
        exigirEntradaConcluida(entrada);
        EstadoItem naEntrada = entrada.estadoNaEntrada(ambiente, item);
        if (!estadoNaSaida.exigeReparoEmRelacaoA(naEntrada)) throw new ReparoSemPiora(item, naEntrada, estadoNaSaida);
        Reparo reparo = Reparo.apontar(ambiente, item, descricao, orcamento, agora);
        reparos.add(reparo);
        return reparo;
    }

    /** RN-V03: only the tenant disputes, within 5 days and while the inspection is open. */
    public void contestar(ReparoId reparoId, PessoaId solicitante, Instant agora) {
        if (!inquilino.equals(solicitante)) throw new AcessoNegado("Só o inquilino contesta reparos");
        if (status == StatusVistoria.CONCLUIDA) throw new ReparoNaoContestavel();
        reparo(reparoId).contestar(agora);
    }

    /**
     * Resolves a dispute. A repair upheld after the conclusion was left out of the settlement, so Financeiro has to
     * charge it apart: hence the event.
     */
    public Optional<ReparoMantidoAposContestacao> resolverContestacao(ReparoId reparoId, boolean mantido) {
        Reparo reparo = reparo(reparoId);
        reparo.resolver(mantido);
        if (mantido && status == StatusVistoria.CONCLUIDA) {
            return Optional.of(new ReparoMantidoAposContestacao(contratoId, reparo.descricao(), reparo.orcamento()));
        }
        return Optional.empty();
    }

    /** Concludes the inspection. The exit one publishes what goes into the deposit settlement. */
    public Optional<VistoriaDeSaidaConcluida> concluir(List<Ambiente> ambientesVistoriados, String nomeDoVistoriador,
                                                       Vistoria entrada, Instant agora) {
        exigirAberta();
        if (ambientesVistoriados.isEmpty()) throw new VistoriaSemAmbientes();
        if (tipo == TipoVistoria.SAIDA) exigirEntradaConcluida(entrada);
        ambientes.clear();
        ambientes.addAll(ambientesVistoriados);
        vistoriador = nomeDoVistoriador;
        concluidaEm = agora;
        status = StatusVistoria.CONCLUIDA;
        if (tipo == TipoVistoria.ENTRADA) return Optional.empty();
        List<ReparoApurado> apurados = reparos.stream().filter(r -> r.status().entraNoAcerto())
                .map(r -> new ReparoApurado(r.descricao(), r.orcamento())).toList();
        int contestados = (int) reparos.stream().filter(r -> r.status() == StatusReparo.CONTESTADO).count();
        return Optional.of(new VistoriaDeSaidaConcluida(contratoId, apurados, contestados, agora));
    }

    public boolean concluida() {
        return status == StatusVistoria.CONCLUIDA;
    }

    private EstadoItem estadoNaEntrada(String ambiente, String item) {
        return ambientes.stream().filter(a -> a.nome().equalsIgnoreCase(ambiente)).findFirst()
                .flatMap(a -> a.item(item)).map(ItemVistoriado::estado)
                .orElseThrow(() -> new ItemNaoVistoriadoNaEntrada(ambiente, item));
    }

    private static void exigirEntradaConcluida(Vistoria entrada) {
        if (entrada == null || entrada.tipo != TipoVistoria.ENTRADA || !entrada.concluida()) {
            throw new EntradaNaoConcluida();
        }
    }

    private void exigirAberta() {
        if (status == StatusVistoria.CONCLUIDA) throw new VistoriaJaConcluida();
    }

    private Reparo reparo(ReparoId reparoId) {
        return reparos.stream().filter(r -> r.id().equals(reparoId)).findFirst()
                .orElseThrow(() -> new NaoEncontrado("Reparo", reparoId));
    }

    public VistoriaId id() {
        return id;
    }

    public ContratoId contratoId() {
        return contratoId;
    }

    public TipoVistoria tipo() {
        return tipo;
    }

    public PessoaId inquilino() {
        return inquilino;
    }

    public LocalDate agendadaPara() {
        return agendadaPara;
    }

    public List<Ambiente> ambientes() {
        return List.copyOf(ambientes);
    }

    public List<Reparo> reparos() {
        return List.copyOf(reparos);
    }

    public StatusVistoria status() {
        return status;
    }

    public String vistoriador() {
        return vistoriador;
    }

    public Instant concluidaEm() {
        return concluidaEm;
    }

    public long versao() {
        return versao;
    }
}
