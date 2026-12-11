package br.pucminas.aval.solicitacoes;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param temporal   where the process runs
 * @param segredoCpf key of the CPF hash (RN02 and the owner of each request)
 */
@ConfigurationProperties("aval")
public record SolicitacoesProperties(Temporal temporal, String segredoCpf) {

    /** @param segredo key of the codec that encrypts the history; the orchestrator uses the same */
    public record Temporal(String endereco, String namespace, String fila, String segredo) {
    }
}
