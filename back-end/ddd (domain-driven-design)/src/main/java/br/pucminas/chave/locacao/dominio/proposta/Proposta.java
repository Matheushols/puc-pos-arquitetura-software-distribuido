package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.anuncio.AnuncioOfertado;
import br.pucminas.chave.locacao.dominio.eventos.PropostaAceita;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Section 10.2: the negotiation of one interested person for one ad. The parties take turns until someone
 * accepts or refuses, for at most 5 rounds, each valid for 48 hours.
 */
@AggregateRoot
public class Proposta {

    /** RN-L01. */
    public static final int RODADAS_MAXIMAS = 5;
    /** RN-L02. */
    public static final Duration VALIDADE_DA_RODADA = Duration.ofHours(48);

    @Identity
    private final PropostaId id;
    private final AnuncioId anuncioId;
    private final PessoaId interessado;
    private final PessoaId proprietario;
    private final LocalDate entradaDesejada;
    private StatusProposta status;
    private final List<RodadaNegociacao> rodadas;
    private final long versao;

    private Proposta(PropostaId id, AnuncioId anuncioId, PessoaId interessado, PessoaId proprietario,
                     LocalDate entradaDesejada, StatusProposta status, List<RodadaNegociacao> rodadas, long versao) {
        this.id = id;
        this.anuncioId = anuncioId;
        this.interessado = interessado;
        this.proprietario = proprietario;
        this.entradaDesejada = entradaDesejada;
        this.status = status;
        this.rodadas = new ArrayList<>(rodadas);
        this.versao = versao;
    }

    public static Proposta abrir(AnuncioOfertado anuncio, PessoaId interessado, Dinheiro valor,
                                 LocalDate entradaDesejada, Instant agora) {
        if (!anuncio.disponivel()) throw new AnuncioIndisponivelParaPropostas(anuncio.anuncioId());
        if (anuncio.proprietario().equals(interessado)) throw new PropostaNoProprioAnuncio();
        exigirValorPositivo(valor);
        Proposta proposta = new Proposta(PropostaId.novo(), anuncio.anuncioId(), Objects.requireNonNull(interessado),
                anuncio.proprietario(), Objects.requireNonNull(entradaDesejada), StatusProposta.EM_NEGOCIACAO,
                List.of(), 0);
        proposta.registrarRodada(Lado.INTERESSADO, valor, agora);
        return proposta;
    }

    public static Proposta reconstituir(PropostaId id, AnuncioId anuncioId, PessoaId interessado,
                                        PessoaId proprietario, LocalDate entradaDesejada, StatusProposta status,
                                        List<RodadaNegociacao> rodadas, long versao) {
        return new Proposta(id, anuncioId, interessado, proprietario, entradaDesejada, status, rodadas, versao);
    }

    /** Which side a person is on; anyone else has no business with this proposal. */
    public Lado ladoDe(PessoaId pessoa) {
        if (interessado.equals(pessoa)) return Lado.INTERESSADO;
        if (proprietario.equals(pessoa)) return Lado.PROPRIETARIO;
        throw new AcessoNegado("Só o interessado e o proprietário participam da negociação");
    }

    public void contrapropor(Lado lado, Dinheiro valor, Instant agora) {
        exigirResposta(lado, agora);
        if (rodadas.size() >= RODADAS_MAXIMAS) throw new LimiteDeRodadasAtingido(rodadas.size());
        exigirValorPositivo(valor);
        registrarRodada(lado, valor, agora);
    }

    public PropostaAceita aceitar(Lado lado, Instant agora) {
        exigirResposta(lado, agora);
        status = StatusProposta.ACEITA;
        return new PropostaAceita(id, anuncioId, valorAcordado(), agora);
    }

    public void recusar(Lado lado, Instant agora) {
        exigirResposta(lado, agora);
        status = StatusProposta.RECUSADA;
    }

    /** RN-L02, by the periodic job. Returns whether the proposal expired now. */
    public boolean expirarSeVencida(Instant agora) {
        if (status != StatusProposta.EM_NEGOCIACAO || !ultimaRodada().expiradaEm(agora)) return false;
        status = StatusProposta.EXPIRADA;
        return true;
    }

    /** RN-L03: another proposal for the same ad was accepted. */
    public void encerrarPorOutraAceita() {
        if (status == StatusProposta.EM_NEGOCIACAO) status = StatusProposta.ENCERRADA;
    }

    public Dinheiro valorAcordado() {
        if (status != StatusProposta.ACEITA) throw new PropostaNaoAceita();
        return ultimaRodada().valor();
    }

    public boolean aceita() {
        return status == StatusProposta.ACEITA;
    }

    private void exigirResposta(Lado lado, Instant agora) {
        if (status != StatusProposta.EM_NEGOCIACAO) throw new PropostaNaoEstaEmNegociacao(status);
        if (ultimaRodada().expiradaEm(agora)) throw new PropostaExpirada();
        if (ultimaRodada().autor() == lado) throw new NaoEhSuaVez();
    }

    private void registrarRodada(Lado autor, Dinheiro valor, Instant agora) {
        rodadas.add(new RodadaNegociacao(rodadas.size() + 1, autor, valor, agora, agora.plus(VALIDADE_DA_RODADA)));
    }

    private RodadaNegociacao ultimaRodada() {
        return rodadas.getLast();
    }

    private static void exigirValorPositivo(Dinheiro valor) {
        if (valor == null || !valor.ehPositivo()) throw new IllegalArgumentException("O valor precisa ser positivo");
    }

    public PropostaId id() {
        return id;
    }

    public AnuncioId anuncioId() {
        return anuncioId;
    }

    public PessoaId interessado() {
        return interessado;
    }

    public PessoaId proprietario() {
        return proprietario;
    }

    public LocalDate entradaDesejada() {
        return entradaDesejada;
    }

    public StatusProposta status() {
        return status;
    }

    public List<RodadaNegociacao> rodadas() {
        return List.copyOf(rodadas);
    }

    public long versao() {
        return versao;
    }
}
