package br.pucminas.volta.antifraude.dominio;

import br.pucminas.volta.eventos.antifraude.AnaliseConcluida;
import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.antifraude.Resultado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** The result of the automatic rules for one purchase and, if it was suspicious, the analyst's decision. */
@Entity
@Table(name = "avaliacao")
public class Avaliacao {

    private static final String SEPARADOR = ",";

    @Id
    @Column(name = "compra_id")
    private UUID compraId;
    @Column(name = "usuario_id")
    private UUID usuarioId;
    private BigDecimal valor;
    @Column(name = "comprada_em")
    private Instant compradaEm;
    @Enumerated(EnumType.STRING)
    private Resultado resultado;
    private String regras;
    @Enumerated(EnumType.STRING)
    @Column(name = "status_analise")
    private StatusAnalise statusAnalise;
    private String analista;
    @Column(name = "avaliada_em")
    private Instant avaliadaEm;
    @Column(name = "decidida_em")
    private Instant decididaEm;
    @Column(name = "correlacao_id")
    private UUID correlacaoId;
    @Version
    private long versao;

    protected Avaliacao() {
    }

    public Avaliacao(CompraEmAvaliacao compra, AvaliadorDeFraude.Veredito veredito, Instant agora, UUID correlacaoId) {
        this.compraId = compra.compraId();
        this.usuarioId = compra.usuarioId();
        this.valor = compra.valor();
        this.compradaEm = compra.compradaEm();
        this.resultado = veredito.resultado();
        this.regras = String.join(SEPARADOR, veredito.regrasDisparadas());
        this.statusAnalise = veredito.resultado() == Resultado.SUSPEITA ? StatusAnalise.PENDENTE : null;
        this.avaliadaEm = agora;
        this.correlacaoId = correlacaoId;
    }

    public CompraAvaliada avaliada() {
        return new CompraAvaliada(compraId, usuarioId, resultado, regras());
    }

    /** RN09: approved, the cashback follows the normal flow; rejected, it is reversed. */
    public AnaliseConcluida concluirAnalise(boolean aprovada, String analista, Instant agora) {
        if (statusAnalise != StatusAnalise.PENDENTE) {
            throw new AnaliseJaConcluidaException("A compra " + compraId + " não está aguardando análise.");
        }
        this.statusAnalise = aprovada ? StatusAnalise.APROVADA : StatusAnalise.REPROVADA;
        this.analista = analista;
        this.decididaEm = agora;
        return new AnaliseConcluida(compraId, usuarioId, aprovada);
    }

    public List<String> regras() {
        return regras.isEmpty() ? List.of() : Arrays.asList(regras.split(SEPARADOR));
    }

    public UUID compraId() {
        return compraId;
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public BigDecimal valor() {
        return valor;
    }

    public Instant compradaEm() {
        return compradaEm;
    }

    public Resultado resultado() {
        return resultado;
    }

    public StatusAnalise statusAnalise() {
        return statusAnalise;
    }

    public String analista() {
        return analista;
    }

    public Instant avaliadaEm() {
        return avaliadaEm;
    }

    public UUID correlacaoId() {
        return correlacaoId;
    }

    public Instant decididaEm() {
        return decididaEm;
    }
}
