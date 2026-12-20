package br.pucminas.balcao.bff;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("balcao")
public record EnderecosProperties(String catalogoUrl, String estoqueUrl, String pedidosUrl, String descontosUrl,
                                  String lojasUrl, Duration tempoLimite, Duration tempoLimiteDoPedido) {
}
