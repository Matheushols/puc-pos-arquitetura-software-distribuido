package br.pucminas.aval.credito.exemplo;

import br.pucminas.aval.comum.http.ClienteInterno;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** A corporate service calling another one: what the rules of section 12 must catch (T22). */
class ChamaContratosDireto {

    RestClient contratos() {
        return ClienteInterno.para("http://contratos:8080", "chave", Duration.ofSeconds(1));
    }
}
