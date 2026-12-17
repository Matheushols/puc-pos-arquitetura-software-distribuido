package br.pucminas.rotaviva.plataforma.teste;

import br.pucminas.rotaviva.plataforma.seguranca.InterceptorDeIdentidade;
import io.grpc.ClientInterceptor;
import io.grpc.Metadata;
import io.grpc.stub.AbstractStub;
import io.grpc.stub.MetadataUtils;

/** Headers that the edge (Envoy) and the people's clients send, for in-process tests. */
public final class Cabecalhos {

    private final Metadata metadados = new Metadata();

    private Cabecalhos() {
    }

    public static Cabecalhos nenhum() {
        return new Cabecalhos();
    }

    /** What Envoy forwards after validating the client certificate (x-forwarded-client-cert). */
    public static Cabecalhos daBorda(String nomeDoCertificado) {
        return new Cabecalhos().certificado(nomeDoCertificado);
    }

    public Cabecalhos certificado(String nomeDoCertificado) {
        metadados.put(InterceptorDeIdentidade.CERTIFICADO_ENCAMINHADO,
                "Hash=teste;Subject=\"CN=" + nomeDoCertificado + "\"");
        return this;
    }

    public Cabecalhos token(String token) {
        metadados.put(InterceptorDeIdentidade.AUTORIZACAO, "Bearer " + token);
        return this;
    }

    public ClientInterceptor interceptador() {
        return MetadataUtils.newAttachHeadersInterceptor(metadados);
    }

    public <S extends AbstractStub<S>> S em(S stub) {
        return stub.withInterceptors(interceptador());
    }
}
