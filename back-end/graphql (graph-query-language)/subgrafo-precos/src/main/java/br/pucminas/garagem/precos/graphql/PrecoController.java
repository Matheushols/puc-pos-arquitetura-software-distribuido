package br.pucminas.garagem.precos.graphql;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.dataloader.DataLoader;
import org.springframework.graphql.data.federation.EntityMapping;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.graphql.execution.BatchLoaderRegistry;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;
import br.pucminas.garagem.precos.financiamento.CalculadoraFinanciamento;
import br.pucminas.garagem.precos.financiamento.ClienteBancoParceiro;
import br.pucminas.garagem.precos.financiamento.Simulacao;
import br.pucminas.garagem.precos.fipe.ComparadorFipe;
import br.pucminas.garagem.precos.fipe.ConsultaFipe;
import br.pucminas.garagem.precos.fipe.ModeloFipe;
import br.pucminas.garagem.precos.fipe.TabelaFipe;
import br.pucminas.garagem.precos.fipe.ValorFipe;
import graphql.schema.DataFetchingEnvironment;
import reactor.core.publisher.Mono;

/** The fields this subgraph adds to {@code Anuncio}. */
@Controller
class PrecoController {

    private static final String FIPE = "fipe";
    private static final String TAXAS = "taxas";
    private static final String AVISO = "Simulação, sem garantia de aprovação";

    PrecoController(BatchLoaderRegistry registro, TabelaFipe tabela, ClienteBancoParceiro banco) {
        registro.<ModeloFipe, ConsultaFipe>forName(FIPE).registerMappedBatchLoader((modelos, ambiente) ->
                Mono.fromCallable(() -> tabela.consultar(modelos)));
        registro.<Integer, BigDecimal>forName(TAXAS).registerMappedBatchLoader((prazos, ambiente) ->
                Mono.fromCallable(() -> prazos.stream()
                        .collect(Collectors.toMap(Function.identity(), banco::taxaMensal))));
    }

    record PrecoReferencia(String codigoFipe, BigDecimal valor, String mesReferencia, double diferencaPercentual,
            boolean abaixoDaFipe) {

        static PrecoReferencia de(Anuncio anuncio, ValorFipe referencia) {
            return new PrecoReferencia(anuncio.codigoFipe(), referencia.valor(), referencia.mesReferencia(),
                    ComparadorFipe.diferencaPercentual(anuncio.preco(), referencia.valor()),
                    ComparadorFipe.abaixoDaFipe(anuncio.preco(), referencia.valor()));
        }
    }

    record SimulacaoFinanciamento(BigDecimal entrada, BigDecimal valorFinanciado, int parcelas, BigDecimal taxaMensal,
            BigDecimal valorParcela, BigDecimal totalPago, BigDecimal juros, String aviso) {

        static SimulacaoFinanciamento de(Simulacao s) {
            return new SimulacaoFinanciamento(s.entrada(), s.valorFinanciado(), s.parcelas(), s.taxaMensal(),
                    s.valorParcela(), s.totalPago(), s.juros(), AVISO);
        }
    }

    @QueryMapping
    boolean precosDisponivel() {
        return true;
    }

    @EntityMapping("Anuncio")
    List<Anuncio> anuncios(List<Map<String, Object>> representacoes) {
        return representacoes.stream().map(PrecoController::ler).toList();
    }

    @SchemaMapping
    CompletableFuture<PrecoReferencia> precoReferencia(Anuncio anuncio, DataFetchingEnvironment ambiente) {
        DataLoader<ModeloFipe, ConsultaFipe> fipe = ambiente.getDataLoader(FIPE);
        return fipe.load(anuncio.modelo()).thenApply(consulta -> switch (consulta) {
            case ConsultaFipe.Respondida respondida -> respondida.valor()
                    .map(valor -> PrecoReferencia.de(anuncio, valor)).orElse(null);
            case ConsultaFipe.Falhou falha -> throw new ErroDeOperacao("SERVICO_EXTERNO_INDISPONIVEL",
                    "Tabela de referência indisponível no momento");
        });
    }

    /** Validates before asking the bank: an invalid simulation makes no external call. */
    @SchemaMapping
    CompletableFuture<SimulacaoFinanciamento> simularFinanciamento(Anuncio anuncio, @Argument BigDecimal entrada,
            @Argument int parcelas, DataFetchingEnvironment ambiente) {
        CalculadoraFinanciamento.validar(anuncio.preco(), entrada, parcelas);
        DataLoader<Integer, BigDecimal> taxas = ambiente.getDataLoader(TAXAS);
        return taxas.load(parcelas).thenApply(taxa -> SimulacaoFinanciamento.de(
                CalculadoraFinanciamento.simular(anuncio.preco(), entrada, parcelas, taxa)));
    }

    /** Representations arrive as raw JSON: the scalars of the schema are not applied to them. */
    private static Anuncio ler(Map<String, Object> representacao) {
        Object preco = representacao.get("preco");
        Object ano = representacao.get("ano");
        return new Anuncio((String) representacao.get("id"), (String) representacao.get("codigoFipe"),
                preco == null ? null : new BigDecimal(preco.toString()),
                ano == null ? null : Integer.valueOf(ano.toString()));
    }
}
