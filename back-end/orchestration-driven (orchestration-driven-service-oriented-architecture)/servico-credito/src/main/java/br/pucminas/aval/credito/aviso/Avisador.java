package br.pucminas.aval.credito.aviso;

import br.pucminas.aval.api.avisos.Aviso;
import br.pucminas.aval.comum.erros.IndisponivelException;
import br.pucminas.aval.comum.http.ClienteInterno;
import br.pucminas.aval.credito.CreditoProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

/**
 * Reports the analyst's decision to whoever started the process. Crédito does not know that a flow is waiting:
 * it only knows a notice URL (section 25).
 */
@Component
public class Avisador {

    private final RestClient http;

    public Avisador(CreditoProperties propriedades) {
        this.http = ClienteInterno.para(propriedades.avisosUrl(), propriedades.chaveServico(), Duration.ofSeconds(5));
    }

    public void avisar(Aviso aviso) {
        try {
            http.post().uri("/interno/v1/avisos").body(aviso).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new IndisponivelException("A decisão foi registrada, mas o aviso não foi entregue. Envie de novo.", e);
        }
    }
}
