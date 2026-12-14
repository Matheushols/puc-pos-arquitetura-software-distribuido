package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.comum.Periodo;
import br.pucminas.chave.linguagem.locacao.AluguelReajustado;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.linguagem.locacao.ContratoEncerrado;
import br.pucminas.chave.linguagem.locacao.FimDoPrazoAlcancado;
import br.pucminas.chave.linguagem.locacao.RescisaoSolicitada;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Section 9.4: the lease, the aggregate with most rules of the system. Rent review, early termination penalty and
 * the end of the lease are asked to it; no application service computes them.
 */
@AggregateRoot
public class Contrato {

    /** RN-L11: days of notice for the employer transfer waiver. */
    public static final int DIAS_DE_AVISO_PARA_DISPENSA = 30;
    /** A lease that nobody signs in this time is cancelled. */
    public static final Duration PRAZO_DE_ASSINATURA = Duration.ofDays(7);
    /** The end of the lease without renewal is announced this many days before. */
    public static final int DIAS_DE_AVISO_DO_FIM_DO_PRAZO = 30;

    @Identity
    private final ContratoId id;
    private final PropostaId propostaId;
    private final AnuncioId anuncioId;
    private final Partes partes;
    private final Periodo vigencia;
    private final Dinheiro aluguelInicial;
    private final int diaVencimento;
    private final IndiceReajuste indice;
    private final Garantia garantia;
    private final MultaRescisoriaPactuada multa;
    private final EncargosPactuados encargos;
    private final List<Reajuste> reajustes;
    private final Set<Signatario> assinaturasPendentes;
    private final Instant criadoEm;
    private Instant assinadoEm;
    private Rescisao rescisao;
    private LocalDate encerradoEm;
    private StatusContrato status;
    private final long versao;

    Contrato(ContratoId id, PropostaId propostaId, AnuncioId anuncioId, Partes partes, Periodo vigencia,
             Dinheiro aluguelInicial, int diaVencimento, IndiceReajuste indice, Garantia garantia,
             MultaRescisoriaPactuada multa, EncargosPactuados encargos, List<Reajuste> reajustes,
             Set<Signatario> assinaturasPendentes, Instant criadoEm, Instant assinadoEm, Rescisao rescisao,
             LocalDate encerradoEm, StatusContrato status, long versao) {
        this.id = id;
        this.propostaId = propostaId;
        this.anuncioId = anuncioId;
        this.partes = partes;
        this.vigencia = vigencia;
        this.aluguelInicial = aluguelInicial;
        this.diaVencimento = diaVencimento;
        this.indice = indice;
        this.garantia = garantia;
        this.multa = multa;
        this.encargos = encargos;
        this.reajustes = new ArrayList<>(reajustes);
        this.assinaturasPendentes = assinaturasPendentes.isEmpty()
                ? EnumSet.noneOf(Signatario.class) : EnumSet.copyOf(assinaturasPendentes);
        this.criadoEm = criadoEm;
        this.assinadoEm = assinadoEm;
        this.rescisao = rescisao;
        this.encerradoEm = encerradoEm;
        this.status = status;
        this.versao = versao;
    }

    public static Contrato reconstituir(ContratoId id, PropostaId propostaId, AnuncioId anuncioId, Partes partes,
                                        Periodo vigencia, Dinheiro aluguelInicial, int diaVencimento,
                                        IndiceReajuste indice, Garantia garantia, MultaRescisoriaPactuada multa,
                                        EncargosPactuados encargos, List<Reajuste> reajustes,
                                        Set<Signatario> assinaturasPendentes, Instant criadoEm, Instant assinadoEm,
                                        Rescisao rescisao, LocalDate encerradoEm, StatusContrato status,
                                        long versao) {
        return new Contrato(id, propostaId, anuncioId, partes, vigencia, aluguelInicial, diaVencimento, indice,
                garantia, multa, encargos, reajustes, assinaturasPendentes, criadoEm, assinadoEm, rescisao,
                encerradoEm, status, versao);
    }

    // ---- signature (RN-L07)

    /**
     * One party signed. When the last one signs, the lease is in force and {@link ContratoAssinado} is returned.
     * A repeated signature (the provider may send the same callback twice) changes nothing.
     */
    public Optional<ContratoAssinado> registrarAssinatura(Signatario signatario, Instant agora) {
        if (!signatariosExigidos().contains(signatario)) throw new SignatarioDesconhecido(signatario);
        if (!assinaturasPendentes.contains(signatario)) return Optional.empty();
        exigirStatus(StatusContrato.AGUARDANDO_ASSINATURA);
        assinaturasPendentes.remove(signatario);
        if (!assinaturasPendentes.isEmpty()) return Optional.empty();
        status = StatusContrato.VIGENTE;
        assinadoEm = agora;
        return Optional.of(new ContratoAssinado(id, anuncioId, partes.proprietario(), partes.inquilino(),
                vigencia.inicio(), vigencia.fim(), aluguelInicial, diaVencimento, encargos.multaPct(),
                encargos.jurosMesPct(), garantia.modalidade().name(), valorDaCaucao(), agora));
    }

    /** Returns whether the lease was cancelled now, for lack of signatures. */
    public boolean cancelarSeSemAssinaturaNoPrazo(Instant agora) {
        if (status != StatusContrato.AGUARDANDO_ASSINATURA || agora.isBefore(criadoEm.plus(PRAZO_DE_ASSINATURA))) {
            return false;
        }
        status = StatusContrato.CANCELADO;
        return true;
    }

    // ---- rent review (RN-L08)

    public Dinheiro aluguelVigente() {
        return reajustes.isEmpty() ? aluguelInicial : reajustes.getLast().novoValor();
    }

    /** The first date on which the next review is allowed: 12 months after the start or the last review. */
    public LocalDate proximoAniversario() {
        LocalDate ultimo = reajustes.isEmpty() ? vigencia.inicio() : reajustes.getLast().data();
        return ultimo.plusYears(1);
    }

    public AluguelReajustado reajustar(LocalDate data, PercentualAcumulado percentual) {
        exigirStatus(StatusContrato.VIGENTE);
        LocalDate ultimo = reajustes.isEmpty() ? vigencia.inicio() : reajustes.getLast().data();
        if (data.isBefore(ultimo.plusYears(1))) throw new ReajusteAntesDeUmAno(ultimo, data);
        Dinheiro anterior = aluguelVigente();
        Dinheiro novo = anterior.vezes(BigDecimal.ONE.add(percentual.comoFracao()));
        reajustes.add(new Reajuste(data, anterior, novo, indice, percentual));
        return new AluguelReajustado(id, data, anterior, novo, indice.name(), percentual.valor());
    }

    // ---- early termination (RN-L10 to RN-L12)

    /** RN-L10 and RN-L11: what the tenant pays to leave on {@code devolucao}, giving notice on {@code avisoEm}. */
    public Dinheiro calcularMultaRescisoria(LocalDate devolucao, MotivoRescisao motivo, LocalDate avisoEm) {
        exigirStatus(StatusContrato.VIGENTE);
        if (!devolucao.isAfter(avisoEm) || !devolucao.isAfter(vigencia.inicio()) || devolucao.isAfter(vigencia.fim())) {
            throw new DevolucaoForaDaVigencia(devolucao);
        }
        if (motivo == MotivoRescisao.TRANSFERENCIA_PELO_EMPREGADOR) {
            long dias = ChronoUnit.DAYS.between(avisoEm, devolucao);
            if (dias < DIAS_DE_AVISO_PARA_DISPENSA) throw new AvisoInsuficienteParaDispensa(dias);
            return Dinheiro.ZERO;
        }
        return aluguelVigente().vezes(multa.alugueis())
                .proporcional(vigencia.mesesRestantesApos(devolucao), vigencia.meses());
    }

    public RescisaoSolicitada solicitarRescisao(LocalDate devolucao, MotivoRescisao motivo, LocalDate avisoEm,
                                                Instant agora) {
        Dinheiro valor = calcularMultaRescisoria(devolucao, motivo, avisoEm);
        rescisao = new Rescisao(devolucao, motivo, valor, agora);
        status = StatusContrato.EM_RESCISAO;
        return new RescisaoSolicitada(id, devolucao, valor, motivo.name());
    }

    // ---- end of the lease

    /** The lease reaches its end without renewal: 30 days before, the exit is scheduled for the day after. */
    public Optional<FimDoPrazoAlcancado> iniciarEncerramentoSeNoFimDoPrazo(LocalDate hoje) {
        if (status != StatusContrato.VIGENTE
                || hoje.isBefore(vigencia.fim().minusDays(DIAS_DE_AVISO_DO_FIM_DO_PRAZO))) {
            return Optional.empty();
        }
        status = StatusContrato.EM_ENCERRAMENTO;
        return Optional.of(new FimDoPrazoAlcancado(id, vigencia.fimExclusivo()));
    }

    /** After the exit inspection and the deposit settlement. Repeating it changes nothing. */
    public Optional<ContratoEncerrado> encerrar(LocalDate data) {
        if (status == StatusContrato.ENCERRADO) return Optional.empty();
        if (status != StatusContrato.EM_RESCISAO && status != StatusContrato.EM_ENCERRAMENTO) {
            throw new ContratoNaoVigente(status);
        }
        status = StatusContrato.ENCERRADO;
        encerradoEm = data;
        return Optional.of(new ContratoEncerrado(id, anuncioId, data));
    }

    // ---- access (section 20)

    public void exigirParte(PessoaId pessoa) {
        if (!partes.inclui(pessoa)) throw new AcessoNegado("Só as partes veem e alteram o contrato");
    }

    public void exigirInquilino(PessoaId pessoa) {
        if (!partes.inquilino().equals(pessoa)) throw new AcessoNegado("Só o inquilino pede a rescisão");
    }

    private Set<Signatario> signatariosExigidos() {
        return signatariosDe(garantia);
    }

    private Dinheiro valorDaCaucao() {
        return garantia instanceof Caucao caucao ? caucao.valor() : Dinheiro.ZERO;
    }

    private void exigirStatus(StatusContrato esperado) {
        if (status != esperado) throw new ContratoNaoVigente(status);
    }

    static Set<Signatario> signatariosDe(Garantia garantia) {
        return garantia instanceof Fianca
                ? EnumSet.allOf(Signatario.class)
                : EnumSet.of(Signatario.PROPRIETARIO, Signatario.INQUILINO);
    }

    public ContratoId id() {
        return id;
    }

    public PropostaId propostaId() {
        return propostaId;
    }

    public AnuncioId anuncioId() {
        return anuncioId;
    }

    public Partes partes() {
        return partes;
    }

    public Periodo vigencia() {
        return vigencia;
    }

    public Dinheiro aluguelInicial() {
        return aluguelInicial;
    }

    public int diaVencimento() {
        return diaVencimento;
    }

    public IndiceReajuste indice() {
        return indice;
    }

    public Garantia garantia() {
        return garantia;
    }

    public MultaRescisoriaPactuada multa() {
        return multa;
    }

    public EncargosPactuados encargos() {
        return encargos;
    }

    public List<Reajuste> reajustes() {
        return List.copyOf(reajustes);
    }

    public Set<Signatario> assinaturasPendentes() {
        return Set.copyOf(assinaturasPendentes);
    }

    public Instant criadoEm() {
        return criadoEm;
    }

    public Instant assinadoEm() {
        return assinadoEm;
    }

    public Optional<Rescisao> rescisao() {
        return Optional.ofNullable(rescisao);
    }

    public LocalDate encerradoEm() {
        return encerradoEm;
    }

    public StatusContrato status() {
        return status;
    }

    public long versao() {
        return versao;
    }
}
