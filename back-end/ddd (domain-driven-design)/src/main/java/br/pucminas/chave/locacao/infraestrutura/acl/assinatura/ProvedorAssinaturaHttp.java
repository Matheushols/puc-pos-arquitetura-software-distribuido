package br.pucminas.chave.locacao.infraestrutura.acl.assinatura;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.locacao.dominio.contrato.Signatario;
import br.pucminas.chave.locacao.dominio.portas.ProvedorAssinatura;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Set;

/** Sends the lease to the (simulated) signature provider, translating to its format and roles. */
@Component
class ProvedorAssinaturaHttp implements ProvedorAssinatura {

    record Envelope(String reference, List<Signer> signers) {
    }

    record Signer(String role) {
    }

    record EnvelopeCriado(@JsonProperty("envelope_id") String envelopeId) {
    }

    private final RestClient http;

    ProvedorAssinaturaHttp(RestClient.Builder construtor, @Value("${chave.integracoes.assinatura-url}") String url) {
        this.http = construtor.baseUrl(url).build();
    }

    @Override
    public String enviarParaAssinatura(ContratoId contratoId, Set<Signatario> signatarios) {
        Envelope envelope = new Envelope(contratoId.toString(),
                signatarios.stream().map(PapelNoProvedor::de).map(Signer::new).toList());
        EnvelopeCriado criado = http.post().uri("/envelopes").body(envelope).retrieve().body(EnvelopeCriado.class);
        return criado == null ? null : criado.envelopeId();
    }
}
