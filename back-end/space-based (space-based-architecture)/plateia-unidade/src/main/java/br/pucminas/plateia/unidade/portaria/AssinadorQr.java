package br.pucminas.plateia.unidade.portaria;

import br.pucminas.plateia.unidade.privacidade.Hmac;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

/** RN13: the QR code carries the ticket, seat, show and CPF hash, signed with HMAC so it cannot be invented. */
public class AssinadorQr {

    private static final String VERSAO = "PLATEIA1";
    private static final Base64.Encoder CODIFICADOR = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODIFICADOR = Base64.getUrlDecoder();

    private final Hmac hmac;

    public AssinadorQr(String segredo) {
        this.hmac = new Hmac(segredo);
    }

    public record Conteudo(String codigo, String lugarId, String showId, String hashCpf) {
    }

    public String assinar(String codigo, String lugarId, String showId, String hashCpf) {
        String conteudo = String.join("|", VERSAO, codigo, lugarId, showId, hashCpf);
        return CODIFICADOR.encodeToString(conteudo.getBytes(StandardCharsets.UTF_8)) + "."
                + CODIFICADOR.encodeToString(hmac.assinar(conteudo));
    }

    public Optional<Conteudo> ler(String qr) {
        try {
            String[] partes = qr.trim().split("\\.");
            if (partes.length != 2) {
                return Optional.empty();
            }
            String conteudo = new String(DECODIFICADOR.decode(partes[0]), StandardCharsets.UTF_8);
            String[] campos = conteudo.split("\\|", -1);
            if (campos.length != 5 || !VERSAO.equals(campos[0])
                    || !hmac.confere(conteudo, DECODIFICADOR.decode(partes[1]))) {
                return Optional.empty();
            }
            return Optional.of(new Conteudo(campos[1], campos[2], campos[3], campos[4]));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
