package br.pucminas.aval.contratos.aviso;

import br.pucminas.aval.api.avisos.Aviso;
import br.pucminas.aval.comum.erros.IndisponivelException;
import br.pucminas.aval.comum.http.ClienteInterno;
import br.pucminas.aval.contratos.ContratosProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

/**
 * Reports a completed signature to whoever started the process. Contratos does not know a flow is waiting: it only
 * knows a notice URL (section 25). A failure answers 503 to the provider, which sends the callback again.
 */
@Component
public class Avisador {

    private final RestClient http;

    public Avisador(ContratosProperties propriedades) {
        this.http = ClienteInterno.para(propriedades.avisosUrl(), propriedades.chaveServico(), Duration.ofSeconds(5));
    }

    public void avisar(Aviso aviso) {
        try {
            http.post().uri("/interno/v1/avisos").body(aviso).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new IndisponivelException("Assinatura registrada, mas o aviso não foi entregue.", e);
        }
    }
}
