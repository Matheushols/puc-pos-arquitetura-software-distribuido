package br.pucminas.hospeda.webhooks;

import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Locale;

/**
 * Section 19, API7 (SSRF): only {@code https} URLs whose name resolves to public addresses. Checked when the
 * partner registers the URL and again before every delivery, since DNS answers can change in between. The names in
 * {@code hospeda.webhooks.hosts-liberados} skip the check (the fake receiver of the Compose file).
 */
@Component
public class ValidadorDeUrl {

    private final List<String> hostsLiberados;

    public ValidadorDeUrl(PropriedadesHospeda propriedades) {
        this.hostsLiberados = propriedades.webhooks().hostsLiberadosOuVazio().stream()
                .map(h -> h.toLowerCase(Locale.ROOT)).toList();
    }

    public URI validar(String url) {
        URI uri = interpretar(url);
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (hostsLiberados.contains(host)) {
            exigirEsquema(uri, "http", "https");
            return uri;
        }
        exigirEsquema(uri, "https");
        for (InetAddress endereco : resolver(host)) {
            if (interno(endereco)) {
                throw new UrlNaoPermitida("A URL aponta para um endereço interno (%s), que não é aceito."
                        .formatted(endereco.getHostAddress()));
            }
        }
        return uri;
    }

    private static URI interpretar(String url) {
        try {
            URI uri = new URI(url);
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null) {
                throw new UrlNaoPermitida("A URL precisa ter um nome de servidor, sem usuário, senha ou fragmento.");
            }
            return uri;
        } catch (URISyntaxException e) {
            throw new UrlNaoPermitida("A URL do webhook não é válida.");
        }
    }

    private static void exigirEsquema(URI uri, String... aceitos) {
        String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!List.of(aceitos).contains(esquema)) {
            throw new UrlNaoPermitida("A URL do webhook precisa usar https.");
        }
    }

    private static InetAddress[] resolver(String host) {
        try {
            return InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new UrlNaoPermitida("O nome %s não foi encontrado no DNS.".formatted(host));
        }
    }

    static boolean interno(InetAddress endereco) {
        if (endereco.isAnyLocalAddress() || endereco.isLoopbackAddress() || endereco.isLinkLocalAddress()
                || endereco.isSiteLocalAddress() || endereco.isMulticastAddress()) {
            return true;
        }
        byte[] b = endereco.getAddress();
        if (endereco instanceof Inet4Address) {
            int primeiro = b[0] & 0xff;
            int segundo = b[1] & 0xff;
            boolean rede0 = primeiro == 0;
            boolean cgnat = primeiro == 100 && segundo >= 64 && segundo <= 127;
            return rede0 || cgnat;
        }
        // IPv6 unique local addresses, fc00::/7.
        return endereco instanceof Inet6Address && (b[0] & 0xfe) == 0xfc;
    }
}
