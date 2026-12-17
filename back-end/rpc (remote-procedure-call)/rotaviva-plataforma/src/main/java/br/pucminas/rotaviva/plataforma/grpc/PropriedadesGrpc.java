package br.pucminas.rotaviva.plataforma.grpc;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * gRPC server and channel settings shared by every service.
 *
 * @param porta                  TCP port of the gRPC server (0 picks a free one)
 * @param emProcesso             when set, the server is in-process under this name (tests, section 19.1)
 * @param reflexao               server reflection, only for the development profile (section 18)
 * @param tamanhoMaximoMensagem  largest inbound message (4 KB for trackers, section 18)
 * @param idadeMaximaConexao     max_connection_age: long connections are recycled to rebalance (section 10.5)
 * @param toleranciaIdadeConexao time the open calls get to finish after max_connection_age
 * @param keepalive              HTTP/2 ping interval of the long calls (section 10.1)
 * @param tls                    mutual TLS between services and with the edge
 */
@ConfigurationProperties("rotaviva.grpc")
public record PropriedadesGrpc(
        @DefaultValue("9090") int porta,
        String emProcesso,
        @DefaultValue("false") boolean reflexao,
        @DefaultValue("4KB") DataSize tamanhoMaximoMensagem,
        @DefaultValue("30m") Duration idadeMaximaConexao,
        @DefaultValue("30s") Duration toleranciaIdadeConexao,
        @DefaultValue("30s") Duration keepalive,
        @DefaultValue Tls tls) {

    public boolean emProcessoAtivo() {
        return emProcesso != null && !emProcesso.isBlank();
    }

    /**
     * @param ativo       requires TLS with client certificates on the server and presents one on channels
     * @param certificado PEM certificate of this service
     * @param chave       PKCS#8 PEM private key of this service
     * @param ca          PEM of the certificate authority that signs services, the edge and trackers
     */
    public record Tls(
            @DefaultValue("false") boolean ativo,
            String certificado,
            String chave,
            String ca) {
    }
}
