package br.pucminas.rotaviva.plataforma.seguranca;

import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;

import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Grpc;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;

/**
 * Resolves the {@link Chamador} of every call (sections 10.4 and 18).
 *
 * <ul>
 * <li>The TLS peer is a trusted service certificate and there is no x-forwarded-client-cert: an internal service.</li>
 * <li>The TLS peer is trusted and sent x-forwarded-client-cert: the call came through Envoy, which validated the
 * client certificate and wrote its subject (SANITIZE_SET overwrites anything the client sent).</li>
 * <li>Any other certificate: a client that connected directly with its own certificate.</li>
 * </ul>
 * Without TLS (tests, development) the peer counts as trusted.
 */
public class InterceptorDeIdentidade implements ServerInterceptor {

    public static final Metadata.Key<String> CERTIFICADO_ENCAMINHADO =
            Metadata.Key.of("x-forwarded-client-cert", Metadata.ASCII_STRING_MARSHALLER);
    public static final Metadata.Key<String> AUTORIZACAO =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    private static final Pattern SUJEITO_XFCC = Pattern.compile("Subject=\"([^\"]*)\"");
    private static final String PREFIXO_BEARER = "Bearer ";

    private final boolean tlsAtivo;
    private final List<String> servicosConfiaveis;
    private final TabelaDeTokens tokens;

    public InterceptorDeIdentidade(boolean tlsAtivo, List<String> servicosConfiaveis, TabelaDeTokens tokens) {
        this.tlsAtivo = tlsAtivo;
        this.servicosConfiaveis = servicosConfiaveis;
        this.tokens = tokens;
    }

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> chamada, Metadata cabecalhos,
            ServerCallHandler<Q, R> proximo) {
        Optional<String> nomeDoPar = nomeNoCertificadoDoPar(chamada);
        boolean parConfiavel = nomeDoPar.map(servicosConfiaveis::contains).orElse(!tlsAtivo);
        String encaminhado = cabecalhos.get(CERTIFICADO_ENCAMINHADO);

        boolean interno = parConfiavel && encaminhado == null;
        String certificado = parConfiavel
                ? Optional.ofNullable(encaminhado).flatMap(InterceptorDeIdentidade::nomeNoXfcc).orElse(null)
                : nomeDoPar.orElse(null);

        String autorizacao = cabecalhos.get(AUTORIZACAO);
        TabelaDeTokens.Titular titular = null;
        if (autorizacao != null) {
            titular = titularDoToken(autorizacao).orElse(null);
            if (titular == null) {
                chamada.close(Status.UNAUTHENTICATED.withDescription("token invalido"), new Metadata());
                return new ServerCall.Listener<>() {
                };
            }
        }
        Chamador chamador = new Chamador(interno, certificado,
                titular == null ? null : titular.papel(), titular == null ? null : titular.sujeito());
        Context contexto = Context.current().withValue(Chamador.CHAVE, chamador);
        return Contexts.interceptCall(contexto, chamada, cabecalhos, proximo);
    }

    private Optional<TabelaDeTokens.Titular> titularDoToken(String autorizacao) {
        if (!autorizacao.startsWith(PREFIXO_BEARER)) {
            return Optional.empty();
        }
        return tokens.titular(autorizacao.substring(PREFIXO_BEARER.length()).trim());
    }

    private static Optional<String> nomeNoCertificadoDoPar(ServerCall<?, ?> chamada) {
        SSLSession sessao = chamada.getAttributes().get(Grpc.TRANSPORT_ATTR_SSL_SESSION);
        if (sessao == null) {
            return Optional.empty();
        }
        try {
            Certificate[] cadeia = sessao.getPeerCertificates();
            if (cadeia.length == 0 || !(cadeia[0] instanceof X509Certificate certificado)) {
                return Optional.empty();
            }
            return nomeComum(certificado.getSubjectX500Principal().getName());
        } catch (SSLPeerUnverifiedException e) {
            return Optional.empty();
        }
    }

    /** Reads the CN of the Subject element that Envoy writes, e.g. {@code Hash=...;Subject="CN=veiculo-1042"}. */
    static Optional<String> nomeNoXfcc(String xfcc) {
        Matcher sujeito = SUJEITO_XFCC.matcher(xfcc);
        return sujeito.find() ? nomeComum(sujeito.group(1)) : Optional.empty();
    }

    static Optional<String> nomeComum(String nomeDistinto) {
        try {
            for (Rdn parte : new LdapName(nomeDistinto).getRdns()) {
                if ("CN".equalsIgnoreCase(parte.getType())) {
                    return Optional.of(parte.getValue().toString());
                }
            }
            return Optional.empty();
        } catch (InvalidNameException e) {
            return Optional.empty();
        }
    }
}
