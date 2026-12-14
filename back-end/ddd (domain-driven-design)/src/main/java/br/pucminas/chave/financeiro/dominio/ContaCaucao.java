package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * RN-L06 and RN-F05: the cash deposit, kept in its own account and settled once at the end of the lease. A lease
 * with another kind of guarantee has an account with nothing deposited, so the settlement works the same way.
 */
@AggregateRoot
public class ContaCaucao {

    @Identity
    private final ContratoId contratoId;
    private final Dinheiro depositado;
    private final Dinheiro rendimentos;
    private AcertoCaucao acerto;
    private final long versao;

    private ContaCaucao(ContratoId contratoId, Dinheiro depositado, Dinheiro rendimentos, AcertoCaucao acerto,
                        long versao) {
        this.contratoId = contratoId;
        this.depositado = depositado;
        this.rendimentos = rendimentos;
        this.acerto = acerto;
        this.versao = versao;
    }

    public static ContaCaucao abrir(ContratoId contratoId, Dinheiro depositado) {
        return new ContaCaucao(contratoId, depositado, Dinheiro.ZERO, null, 0);
    }

    public static ContaCaucao reconstituir(ContratoId contratoId, Dinheiro depositado, Dinheiro rendimentos,
                                           AcertoCaucao acerto, long versao) {
        return new ContaCaucao(contratoId, depositado, rendimentos, acerto, versao);
    }

    public AcertoCaucao acertar(List<Debito> debitos, LocalDate data) {
        if (acerto != null) throw new CaucaoJaAcertada();
        acerto = new AcertoCaucao(depositado, rendimentos, debitos, data);
        return acerto;
    }

    public boolean acertada() {
        return acerto != null;
    }

    public ContratoId contratoId() {
        return contratoId;
    }

    public Dinheiro depositado() {
        return depositado;
    }

    public Dinheiro rendimentos() {
        return rendimentos;
    }

    public Optional<AcertoCaucao> acerto() {
        return Optional.ofNullable(acerto);
    }

    public long versao() {
        return versao;
    }
}
