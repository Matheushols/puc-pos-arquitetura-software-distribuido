package br.pucminas.plantao.apresentacao.fila;

import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.servicos.PoliticaTempoAlvo;
import br.pucminas.plantao.modelo.dados.Situacao;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Section 9.1: one line of the queue. Raw properties ({@code minutosNaCor}, {@code tempoAlvoMin}) and computed
 * ones ({@code textoEspera}, {@code situacao}, {@code percentualDoAlvo}), recomputed by {@link #recalcular} on
 * every clock tick.
 */
public final class LinhaFilaViewModel {

    private final UUID atendimentoId;
    private final String senha;
    private final String nomeExibicao;
    private final PoliticaTempoAlvo politica;

    private final Propriedade<Cor> cor;
    private final Propriedade<String> queixa;
    private final Propriedade<Integer> tempoAlvoMin;
    private final Propriedade<Integer> minutosNaCor = new Propriedade<>(0);
    private final Propriedade<String> textoEspera = new Propriedade<>("");
    private final Propriedade<Situacao> situacao = new Propriedade<>(Situacao.NO_PRAZO);
    private final Propriedade<Integer> percentualDoAlvo = new Propriedade<>(0);
    private volatile Instant entradaNaCor;
    private volatile Instant fimDaTriagem;

    private LinhaFilaViewModel(ItemFila item, PoliticaTempoAlvo politica) {
        this.atendimentoId = item.atendimentoId();
        this.senha = item.senha();
        this.nomeExibicao = item.nomeExibicao();
        this.politica = politica;
        this.cor = new Propriedade<>(item.cor());
        this.queixa = new Propriedade<>(item.queixa());
        this.tempoAlvoMin = new Propriedade<>(item.cor().tempoAlvoMin());
        this.entradaNaCor = item.entradaNaCor();
        this.fimDaTriagem = item.fimDaTriagem();
    }

    public static LinhaFilaViewModel de(ItemFila item) {
        return de(item, PoliticaTempoAlvo.PADRAO);
    }

    public static LinhaFilaViewModel de(ItemFila item, PoliticaTempoAlvo politica) {
        return new LinhaFilaViewModel(item, politica);
    }

    /** A reclassification changes colour and entry time of the same line. */
    void atualizar(ItemFila item) {
        this.entradaNaCor = item.entradaNaCor();
        this.fimDaTriagem = item.fimDaTriagem();
        cor.definir(item.cor());
        queixa.definir(item.queixa());
        tempoAlvoMin.definir(item.cor().tempoAlvoMin());
    }

    /** RN03 to RN05. */
    public void recalcular(Instant agora) {
        int minutos = (int) Duration.between(entradaNaCor, agora).toMinutes();
        int percentual = politica.percentualDoAlvo(cor.get(), minutos);

        minutosNaCor.definir(minutos);
        percentualDoAlvo.definir(percentual);
        textoEspera.definir(minutos + " min / alvo " + cor.get().tempoAlvoMin() + " min");
        situacao.definir(politica.situacao(percentual));
    }

    /** Minutes since the end of triage, for the "longest wait" of the header. */
    int minutosDesdeATriagem(Instant agora) {
        return (int) Duration.between(fimDaTriagem, agora).toMinutes();
    }

    public UUID atendimentoId() {
        return atendimentoId;
    }

    public String senha() {
        return senha;
    }

    public String nomeExibicao() {
        return nomeExibicao;
    }

    public Propriedade<Cor> cor() {
        return cor;
    }

    public Propriedade<String> queixa() {
        return queixa;
    }

    public Propriedade<Integer> tempoAlvoMin() {
        return tempoAlvoMin;
    }

    public Propriedade<Integer> minutosNaCor() {
        return minutosNaCor;
    }

    public Propriedade<String> textoEspera() {
        return textoEspera;
    }

    public Propriedade<Situacao> situacao() {
        return situacao;
    }

    public Propriedade<Integer> percentualDoAlvo() {
        return percentualDoAlvo;
    }
}
