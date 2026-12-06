package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.spi.Local;
import br.pucminas.despacha.spi.Pacote;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** A quote with its options and plugin results, stored together in one transaction. */
@Entity
@Table(name = "cotacao")
class CotacaoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private long lojaId;
    private String cepOrigem;
    private String cepDestino;
    private int comprimentoCm;
    private int larguraCm;
    private int alturaCm;
    private BigDecimal pesoRealKg;
    private BigDecimal pesoCubadoKg;
    private BigDecimal pesoTaxadoKg;
    private BigDecimal valorPedido;
    private Instant criadaEm;
    private Instant expiraEm;

    @OneToMany(mappedBy = "cotacao", cascade = CascadeType.PERSIST)
    @OrderBy("posicao")
    private List<OpcaoFreteEntity> opcoes = new ArrayList<>();

    @OneToMany(mappedBy = "cotacao", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<ResultadoPluginEntity> resultados = new ArrayList<>();

    protected CotacaoEntity() {
    }

    static CotacaoEntity de(Cotacao cotacao) {
        CotacaoEntity entidade = new CotacaoEntity();
        Pacote pacote = cotacao.pacote();
        entidade.lojaId = cotacao.lojaId();
        entidade.cepOrigem = cotacao.origem().cep();
        entidade.cepDestino = cotacao.destino().cep();
        entidade.comprimentoCm = pacote.comprimentoCm();
        entidade.larguraCm = pacote.larguraCm();
        entidade.alturaCm = pacote.alturaCm();
        entidade.pesoRealKg = pacote.pesoRealKg();
        entidade.pesoCubadoKg = cotacao.pesoCubadoKg();
        entidade.pesoTaxadoKg = pacote.pesoTaxadoKg();
        entidade.valorPedido = cotacao.valorPedido();
        entidade.criadaEm = cotacao.criadaEm();
        entidade.expiraEm = cotacao.expiraEm();
        cotacao.opcoes().forEach(opcao -> entidade.opcoes.add(OpcaoFreteEntity.de(opcao, entidade)));
        cotacao.resultados().forEach(resultado -> entidade.resultados.add(ResultadoPluginEntity.de(resultado, entidade)));
        return entidade;
    }

    /** ZIP codes are stored as typed; city, state and coordinates come back from the ZIP table. */
    Cotacao paraDominio(Function<String, Local> resolverCep) {
        Pacote pacote = new Pacote(comprimentoCm, larguraCm, alturaCm, pesoRealKg, pesoTaxadoKg);
        return new Cotacao(id, lojaId, resolverCep.apply(cepOrigem), resolverCep.apply(cepDestino), pacote, pesoCubadoKg,
                valorPedido, criadaEm, expiraEm, opcoes.stream().map(OpcaoFreteEntity::paraDominio).toList(),
                resultados.stream().map(ResultadoPluginEntity::paraDominio).toList());
    }
}
