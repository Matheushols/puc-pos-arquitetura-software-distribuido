package br.pucminas.lastro.dominio;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** A bank entry and its reconciliation lifecycle (section 12.2). */
@Entity
@Table(name = "lancamento")
public class Lancamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id")
    private ContaBancaria conta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "importacao_id")
    private Importacao importacao;

    @Column(nullable = false, length = 80)
    private String chave;

    @Column(length = 80)
    private String fitid;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 255)
    private String historico;

    @Column(name = "historico_normalizado", nullable = false, length = 255)
    private String historicoNormalizado;

    @Column(nullable = false, length = 80)
    private String categoria;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private StatusLancamento status = StatusLancamento.PENDENTE;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private OrigemConciliacao origem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "titulo_id")
    private Titulo titulo;

    private Integer pontuacao;

    @OneToMany(mappedBy = "lancamento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("posicao")
    private List<Sugestao> sugestoes = new ArrayList<>();

    protected Lancamento() {
    }

    /** A new entry starts PENDENTE; the reconciler's decision is applied with the methods below. */
    public Lancamento(ContaBancaria conta, Importacao importacao, String chave, String fitid, LocalDate data,
                      BigDecimal valor, String historico, String historicoNormalizado, String categoria) {
        this.conta = conta;
        this.importacao = importacao;
        this.chave = chave;
        this.fitid = fitid;
        this.data = data;
        this.valor = valor;
        this.historico = historico;
        this.historicoNormalizado = historicoNormalizado;
        this.categoria = categoria;
    }

    /** RN17: automatic reconciliation by the pipeline. */
    public void conciliarAutomaticamente(Titulo tituloEscolhido, int pontos) {
        exigirStatus(Set.of(StatusLancamento.PENDENTE));
        conciliar(tituloEscolhido, OrigemConciliacao.AUTOMATICA);
        pontuacao = pontos;
    }

    /** RF10 and RF11: a person confirms a suggestion or links a pending entry to a bill. */
    public void conciliarManualmente(Titulo tituloEscolhido) {
        exigirStatus(Set.of(StatusLancamento.SUGESTAO, StatusLancamento.PENDENTE));
        int pontosDaSugestao = sugestoes.stream()
                .filter(sugestao -> sugestao.getTitulo().getId().equals(tituloEscolhido.getId()))
                .mapToInt(Sugestao::getPontuacao).findFirst().orElse(0);
        conciliar(tituloEscolhido, OrigemConciliacao.MANUAL);
        pontuacao = pontosDaSugestao == 0 ? null : pontosDaSugestao;
    }

    private void conciliar(Titulo tituloEscolhido, OrigemConciliacao comoFoi) {
        if (!tituloEscolhido.estaAberto()) {
            throw new TituloJaBaixadoException(tituloEscolhido.getId());
        }
        tituloEscolhido.baixar(data);
        titulo = tituloEscolhido;
        status = StatusLancamento.CONCILIADO;
        origem = comoFoi;
        categoria = tituloEscolhido.getCategoria();
        sugestoes.clear();
    }

    /** RN17 by a rule, or RF12 by a person. */
    public void registrarSemTitulo(String novaCategoria, OrigemConciliacao comoFoi) {
        exigirStatus(Set.of(StatusLancamento.PENDENTE));
        status = StatusLancamento.REGISTRADO_SEM_TITULO;
        origem = comoFoi;
        categoria = novaCategoria;
    }

    /** RN17: candidates found, but no single one strong enough. */
    public void sugerir(List<Titulo> titulos, List<Integer> pontuacoes) {
        exigirStatus(Set.of(StatusLancamento.PENDENTE));
        for (int i = 0; i < titulos.size(); i++) {
            sugestoes.add(new Sugestao(this, titulos.get(i), pontuacoes.get(i), i + 1));
        }
        status = StatusLancamento.SUGESTAO;
    }

    public void rejeitarSugestoes() {
        exigirStatus(Set.of(StatusLancamento.SUGESTAO));
        sugestoes.clear();
        status = StatusLancamento.PENDENTE;
    }

    /** RF13 and RN22: the bill goes back to ABERTO and the entry to PENDENTE. */
    public void desfazer() {
        exigirStatus(Set.of(StatusLancamento.CONCILIADO, StatusLancamento.REGISTRADO_SEM_TITULO));
        if (titulo != null) {
            titulo.reabrir();
            titulo = null;
        }
        status = StatusLancamento.PENDENTE;
        origem = null;
        pontuacao = null;
    }

    private void exigirStatus(Set<StatusLancamento> permitidos) {
        if (!permitidos.contains(status)) {
            throw new OperacaoInvalidaException("O lançamento %d está %s.".formatted(id, status));
        }
    }

    public Long getId() {
        return id;
    }

    public ContaBancaria getConta() {
        return conta;
    }

    public Importacao getImportacao() {
        return importacao;
    }

    public String getChave() {
        return chave;
    }

    public String getFitid() {
        return fitid;
    }

    public LocalDate getData() {
        return data;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getHistorico() {
        return historico;
    }

    public String getHistoricoNormalizado() {
        return historicoNormalizado;
    }

    public String getCategoria() {
        return categoria;
    }

    public StatusLancamento getStatus() {
        return status;
    }

    public OrigemConciliacao getOrigem() {
        return origem;
    }

    public Titulo getTitulo() {
        return titulo;
    }

    public Integer getPontuacao() {
        return pontuacao;
    }

    public List<Sugestao> getSugestoes() {
        return List.copyOf(sugestoes);
    }

    public Sentido getSentido() {
        return Sentido.doValor(valor);
    }
}
