package br.pucminas.chave.anuncios.dominio;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Endereco;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.linguagem.anuncios.AnuncioPublicado;
import br.pucminas.chave.linguagem.anuncios.AnuncioRetirado;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.util.Objects;

/** Section 10.1: a public offer of one home, with the asking rent. */
@AggregateRoot
public class Anuncio {

    @Identity
    private final AnuncioId id;
    private final PessoaId proprietario;
    private final Endereco endereco;
    private final Caracteristicas caracteristicas;
    private Dinheiro valorPedido;
    private StatusAnuncio status;
    private ContratoId contratoId;
    private final long versao;

    private Anuncio(AnuncioId id, PessoaId proprietario, Endereco endereco, Caracteristicas caracteristicas,
                    Dinheiro valorPedido, StatusAnuncio status, ContratoId contratoId, long versao) {
        this.id = id;
        this.proprietario = proprietario;
        this.endereco = endereco;
        this.caracteristicas = caracteristicas;
        this.valorPedido = valorPedido;
        this.status = status;
        this.contratoId = contratoId;
        this.versao = versao;
    }

    public static Anuncio publicar(PessoaId proprietario, Endereco endereco, Caracteristicas caracteristicas,
                                   Dinheiro valorPedido) {
        exigirValorPositivo(valorPedido);
        return new Anuncio(AnuncioId.novo(), Objects.requireNonNull(proprietario), Objects.requireNonNull(endereco),
                Objects.requireNonNull(caracteristicas), valorPedido, StatusAnuncio.DISPONIVEL, null, 0);
    }

    /** Rebuilds an ad read from the database. */
    public static Anuncio reconstituir(AnuncioId id, PessoaId proprietario, Endereco endereco,
                                       Caracteristicas caracteristicas, Dinheiro valorPedido, StatusAnuncio status,
                                       ContratoId contratoId, long versao) {
        return new Anuncio(id, proprietario, endereco, caracteristicas, valorPedido, status, contratoId, versao);
    }

    /** The event that tells Locação this ad takes proposals. */
    public AnuncioPublicado publicacao() {
        if (status != StatusAnuncio.DISPONIVEL) throw new AnuncioIndisponivel(id, status);
        return new AnuncioPublicado(id, proprietario, valorPedido, endereco);
    }

    /** RN-A02: reacting to ContratoAssinado. Repeating it for the same lease changes nothing. */
    public void marcarAlugado(ContratoId contrato) {
        if (status == StatusAnuncio.ALUGADO && contrato.equals(contratoId)) return;
        if (status != StatusAnuncio.DISPONIVEL) throw new AnuncioIndisponivel(id, status);
        status = StatusAnuncio.ALUGADO;
        contratoId = contrato;
    }

    /** RN-A02: reacting to ContratoEncerrado. The ad leaves the search until the owner lists it again. */
    public void desocupar(ContratoId contrato) {
        if (status != StatusAnuncio.ALUGADO || !contrato.equals(contratoId)) return;
        status = StatusAnuncio.DESOCUPADO;
    }

    public AnuncioPublicado republicar(PessoaId solicitante, Dinheiro novoValorPedido) {
        exigirProprietario(solicitante);
        if (status != StatusAnuncio.DESOCUPADO) throw new AnuncioIndisponivel(id, status);
        if (novoValorPedido != null) {
            exigirValorPositivo(novoValorPedido);
            valorPedido = novoValorPedido;
        }
        status = StatusAnuncio.DISPONIVEL;
        contratoId = null;
        return publicacao();
    }

    public AnuncioRetirado retirar(PessoaId solicitante) {
        exigirProprietario(solicitante);
        if (status == StatusAnuncio.ALUGADO || status == StatusAnuncio.RETIRADO) {
            throw new AnuncioIndisponivel(id, status);
        }
        status = StatusAnuncio.RETIRADO;
        return new AnuncioRetirado(id);
    }

    private void exigirProprietario(PessoaId solicitante) {
        if (!proprietario.equals(solicitante)) throw new AcessoNegado("Só o proprietário altera o anúncio");
    }

    private static void exigirValorPositivo(Dinheiro valor) {
        if (valor == null || !valor.ehPositivo()) throw new ValorPedidoInvalido();
    }

    public AnuncioId id() {
        return id;
    }

    public PessoaId proprietario() {
        return proprietario;
    }

    public Endereco endereco() {
        return endereco;
    }

    public Caracteristicas caracteristicas() {
        return caracteristicas;
    }

    public Dinheiro valorPedido() {
        return valorPedido;
    }

    public StatusAnuncio status() {
        return status;
    }

    public ContratoId contratoId() {
        return contratoId;
    }

    public long versao() {
        return versao;
    }
}
