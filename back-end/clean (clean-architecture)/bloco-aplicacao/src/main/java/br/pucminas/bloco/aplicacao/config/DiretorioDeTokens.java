package br.pucminas.bloco.aplicacao.config;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.CondominioId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

/**
 * Identity is not the subject of this system: the sample users and their bearer tokens come from configuration.
 * Only SHA-256 hashes of the tokens are kept, and a user whose token is missing or too short is disabled.
 */
@Component
public class DiretorioDeTokens implements AutenticadorDeToken {

    static final int TAMANHO_MINIMO = 16;
    private static final Logger LOG = LoggerFactory.getLogger(DiretorioDeTokens.class);

    private final Map<String, Solicitante> porHash = new HashMap<>();

    public DiretorioDeTokens(PropriedadesDoBloco propriedades) {
        for (PropriedadesDoBloco.Usuario usuario : propriedades.usuarios()) {
            String token = usuario.token() == null ? "" : usuario.token().strip();
            if (token.length() < TAMANHO_MINIMO || token.startsWith("-")) {
                LOG.warn("usuário {} desativado: token ausente ou com menos de {} caracteres", usuario.login(),
                        TAMANHO_MINIMO);
                continue;
            }
            porHash.put(hash(token), new Solicitante(usuario.login(), usuario.papel(),
                    usuario.condominio() == null ? null : new CondominioId(usuario.condominio()), usuario.unidade()));
        }
    }

    @Override
    public Optional<Solicitante> autenticar(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        return Optional.ofNullable(porHash.get(hash(token.strip())));
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
