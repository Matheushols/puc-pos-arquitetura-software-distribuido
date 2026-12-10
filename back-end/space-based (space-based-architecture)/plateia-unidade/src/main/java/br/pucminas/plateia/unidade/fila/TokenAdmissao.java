package br.pucminas.plateia.unidade.fila;

import br.pucminas.plateia.modelo.PosicaoFila;
import br.pucminas.plateia.unidade.erro.Erros;
import br.pucminas.plateia.unidade.privacidade.Hmac;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

/**
 * Signed admission token (section 17): bound to the queue position, the CPF hash and the device, valid until the
 * end of the 5 minute window. Nobody reaches the reservation without one.
 */
public class TokenAdmissao {

    private static final Base64.Encoder CODIFICADOR = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODIFICADOR = Base64.getUrlDecoder();

    private final Hmac hmac;

    public TokenAdmissao(String segredo) {
        this.hmac = new Hmac(segredo);
    }

    public record Dados(String tokenFila, String showId, String hashCpf, String dispositivo, Instant expiraEm) {
    }

    public String emitir(PosicaoFila posicao) {
        String conteudo = String.join("|", posicao.tokenFila(), posicao.showId(), posicao.hashCpf(),
                posicao.dispositivo() == null ? "" : posicao.dispositivo(),
                Long.toString(posicao.admitidoAte().getEpochSecond()));
        return CODIFICADOR.encodeToString(conteudo.getBytes(StandardCharsets.UTF_8)) + "."
                + CODIFICADOR.encodeToString(hmac.assinar(conteudo));
    }

    public Dados validar(String token, Instant agora) {
        Dados dados = ler(token);
        if (!agora.isBefore(dados.expiraEm())) {
            throw Erros.aguardeSuaVez("A sua janela para reservar terminou. Entre na fila de novo.");
        }
        return dados;
    }

    private Dados ler(String token) {
        try {
            String[] partes = token.split("\\.");
            String conteudo = new String(DECODIFICADOR.decode(partes[0]), StandardCharsets.UTF_8);
            if (partes.length != 2 || !hmac.confere(conteudo, DECODIFICADOR.decode(partes[1]))) {
                throw invalido();
            }
            String[] campos = conteudo.split("\\|", -1);
            return new Dados(campos[0], campos[1], campos[2], campos[3].isEmpty() ? null : campos[3],
                    Instant.ofEpochSecond(Long.parseLong(campos[4])));
        } catch (RuntimeException e) {
            if (e instanceof br.pucminas.plateia.unidade.erro.ErroNegocio negocio) {
                throw negocio;
            }
            throw invalido();
        }
    }

    private static RuntimeException invalido() {
        return Erros.aguardeSuaVez("Token de admissão ausente ou inválido.");
    }
}
