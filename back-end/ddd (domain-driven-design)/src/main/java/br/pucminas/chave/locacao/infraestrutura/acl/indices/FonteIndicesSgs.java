package br.pucminas.chave.locacao.infraestrutura.acl.indices;

import br.pucminas.chave.locacao.dominio.contrato.IndiceIndisponivel;
import br.pucminas.chave.locacao.dominio.contrato.IndiceReajuste;
import br.pucminas.chave.locacao.dominio.contrato.PercentualAcumulado;
import br.pucminas.chave.locacao.dominio.portas.FonteIndices;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.YearMonth;
import java.util.List;

/**
 * {@link FonteIndices} over the public time series system of the Central Bank (WireMock in the Compose file and
 * in the tests), in the same URL format.
 */
@Component
class FonteIndicesSgs implements FonteIndices {

    private final RestClient http;
    private final SeriesDeIndices series;

    FonteIndicesSgs(RestClient.Builder construtor, SeriesDeIndices series) {
        this.http = construtor.baseUrl(series.integracoes().indicesUrl()).build();
        this.series = series;
    }

    @Override
    public PercentualAcumulado acumulado12Meses(IndiceReajuste indice, YearMonth ultimoMes) {
        SeriesDeIndices.Serie serie = series.seriesDeIndices().get(indice);
        YearMonth primeiroMes = serie.tipo() == SeriesDeIndices.Tipo.MENSAL ? ultimoMes.minusMonths(11) : ultimoMes;
        try {
            List<TradutorSerieSgs.ValorDaSerie> valores = http.get()
                    .uri("/dados/serie/bcdata.sgs.{codigo}/dados?formato=json&dataInicial={inicio}&dataFinal={fim}",
                            serie.codigo(), primeiroMes.atDay(1).format(TradutorSerieSgs.DATA),
                            ultimoMes.atEndOfMonth().format(TradutorSerieSgs.DATA))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return TradutorSerieSgs.traduzir(valores == null ? List.of() : valores, serie.tipo(), ultimoMes);
        } catch (RestClientException e) {
            throw new IndiceIndisponivel("falha ao consultar a série " + serie.codigo() + ": " + e.getMessage());
        }
    }
}
