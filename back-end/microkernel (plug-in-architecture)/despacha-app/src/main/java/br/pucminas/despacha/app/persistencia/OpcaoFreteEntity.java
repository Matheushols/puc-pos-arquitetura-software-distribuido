package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.Destaque;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.spi.Modalidade;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "opcao_frete")
class OpcaoFreteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "cotacao_id")
    private CotacaoEntity cotacao;
    private String pluginId;
    private String transportadora;
    private String servico;
    @Enumerated(EnumType.STRING)
    private Modalidade modalidade;
    private BigDecimal precoOriginal;
    private BigDecimal precoFinal;
    private boolean gratis;
    private int prazoDiasUteis;
    /** Comma-separated tags, such as "MAIS_BARATA,MAIS_RAPIDA". */
    private String destaques;
    private int posicao;

    protected OpcaoFreteEntity() {
    }

    static OpcaoFreteEntity de(OpcaoFrete opcao, CotacaoEntity cotacao) {
        OpcaoFreteEntity entidade = new OpcaoFreteEntity();
        entidade.cotacao = cotacao;
        entidade.pluginId = opcao.pluginId();
        entidade.transportadora = opcao.transportadora();
        entidade.servico = opcao.servico();
        entidade.modalidade = opcao.modalidade();
        entidade.precoOriginal = opcao.precoOriginal();
        entidade.precoFinal = opcao.precoFinal();
        entidade.gratis = opcao.gratis();
        entidade.prazoDiasUteis = opcao.prazoDiasUteis();
        entidade.destaques = opcao.destaques().stream().sorted().map(Destaque::name).collect(Collectors.joining(","));
        entidade.posicao = opcao.posicao();
        return entidade;
    }

    Long id() {
        return id;
    }

    OpcaoFrete paraDominio() {
        return new OpcaoFrete(id, pluginId, transportadora, servico, modalidade, precoOriginal, precoFinal, gratis,
                prazoDiasUteis, destaques(), posicao);
    }

    private Set<Destaque> destaques() {
        if (destaques == null || destaques.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(destaques.split(",")).map(Destaque::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Destaque.class)));
    }
}
