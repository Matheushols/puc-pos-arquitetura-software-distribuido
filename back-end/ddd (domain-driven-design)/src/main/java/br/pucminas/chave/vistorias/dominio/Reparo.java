package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

import java.time.Duration;
import java.time.Instant;

/** A repair noted in the exit inspection, with its estimated cost. Changed only through its Vistoria. */
@Entity
public class Reparo {

    static final Duration PRAZO_DE_CONTESTACAO = Duration.ofDays(5);

    @Identity
    private final ReparoId id;
    private final String ambiente;
    private final String item;
    private final String descricao;
    private final Dinheiro orcamento;
    private final Instant apontadoEm;
    private StatusReparo status;

    private Reparo(ReparoId id, String ambiente, String item, String descricao, Dinheiro orcamento,
                   Instant apontadoEm, StatusReparo status) {
        this.id = id;
        this.ambiente = ambiente;
        this.item = item;
        this.descricao = descricao;
        this.orcamento = orcamento;
        this.apontadoEm = apontadoEm;
        this.status = status;
    }

    static Reparo apontar(String ambiente, String item, String descricao, Dinheiro orcamento, Instant agora) {
        if (!orcamento.ehPositivo()) throw new IllegalArgumentException("O orçamento do reparo deve ser positivo");
        return new Reparo(ReparoId.novo(), ambiente, item, descricao, orcamento, agora, StatusReparo.APONTADO);
    }

    public static Reparo reconstituir(ReparoId id, String ambiente, String item, String descricao, Dinheiro orcamento,
                                      Instant apontadoEm, StatusReparo status) {
        return new Reparo(id, ambiente, item, descricao, orcamento, apontadoEm, status);
    }

    void contestar(Instant agora) {
        if (status != StatusReparo.APONTADO) throw new ReparoNaoContestavel();
        if (agora.isAfter(apontadoEm.plus(PRAZO_DE_CONTESTACAO))) throw new PrazoDeContestacaoEncerrado();
        status = StatusReparo.CONTESTADO;
    }

    void resolver(boolean mantido) {
        if (status != StatusReparo.CONTESTADO) throw new ReparoNaoContestado();
        status = mantido ? StatusReparo.MANTIDO : StatusReparo.CANCELADO;
    }

    public ReparoId id() {
        return id;
    }

    public String ambiente() {
        return ambiente;
    }

    public String item() {
        return item;
    }

    public String descricao() {
        return descricao;
    }

    public Dinheiro orcamento() {
        return orcamento;
    }

    public Instant apontadoEm() {
        return apontadoEm;
    }

    public StatusReparo status() {
        return status;
    }
}
