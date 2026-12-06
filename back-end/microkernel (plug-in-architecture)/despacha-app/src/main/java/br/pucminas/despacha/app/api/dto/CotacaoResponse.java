package br.pucminas.despacha.app.api.dto;

import br.pucminas.despacha.nucleo.dominio.Destaque;
import br.pucminas.despacha.nucleo.dominio.StatusResultado;
import br.pucminas.despacha.spi.Modalidade;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Section 15.2. */
public record CotacaoResponse(long id, Instant expiraEm, Destino destino, Pesos pacote, List<Opcao> opcoes,
                              List<ResultadoPorPlugin> resultadosPorPlugin, List<String> avisos) {

    public record Destino(String cep, String cidade, String uf, boolean capital) {
    }

    public record Pesos(BigDecimal pesoRealKg, BigDecimal pesoCubadoKg, BigDecimal pesoTaxadoKg) {
    }

    public record Opcao(long id, String transportadora, String servico, Modalidade modalidade, BigDecimal precoOriginal,
                        BigDecimal precoFinal, boolean gratis, int prazoDiasUteis, List<Destaque> destaques) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ResultadoPorPlugin(String plugin, StatusResultado status, String motivo, long duracaoMs) {
    }
}
