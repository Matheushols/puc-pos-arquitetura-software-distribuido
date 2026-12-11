package br.pucminas.aval.orquestrador.worker;

import br.pucminas.aval.orquestrador.fluxo.PoliticasDeTentativa;
import br.pucminas.aval.orquestrador.fluxo.Prazos;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Section 19.7. */
@ConfigurationProperties("aval")
public record OrquestradorProperties(Temporal temporal, Prazos prazos, PoliticasDeTentativa atividades,
                                     Servicos servicos) {

    /** @param segredo key of the codec that encrypts the history; the business service uses the same */
    public record Temporal(String endereco, String namespace, String fila, String segredo) {
    }

    /** @param chave service key of the internal routes */
    public record Servicos(String clientes, String credito, String contratos, String pagamentos, String simulador,
                           String infra, String chave, Duration tempoLimite) {
    }
}
