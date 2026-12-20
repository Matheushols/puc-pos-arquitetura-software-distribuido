package br.pucminas.balcao.monolito;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * The customer login stays in the monolith, so it signs the token every service validates (section 13.2). The key
 * lives only in memory: a restart invalidates the tokens, and the services fetch the new public key by its id.
 */
@Component
class Tokens {

    static final Duration VALIDADE = Duration.ofHours(8);

    private final RSAKey chave;
    private final String emissor;
    private final ProtecaoDoCpf protecao;

    Tokens(@Value("${balcao.emissor}") String emissor, ProtecaoDoCpf protecao) throws JOSEException {
        this.chave = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256).generate();
        this.emissor = emissor;
        this.protecao = protecao;
    }

    record Usuario(UUID id, String nome, String papel, String cpf, Integer loja, String crf) {
    }

    String emitir(Usuario usuario) {
        Instant agora = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(emissor).subject(usuario.id().toString())
                .issueTime(Date.from(agora)).expirationTime(Date.from(agora.plus(VALIDADE)))
                .claim("nome", usuario.nome()).claim("papel", usuario.papel());
        if (usuario.cpf() != null) {
            // The group of the migration needs a stable value; Descontos needs the CPF itself, sealed to it.
            claims.claim("cpf_hash", protecao.hash(usuario.cpf())).claim("cpf_ref", protecao.cifrar(usuario.cpf()));
        }
        if (usuario.loja() != null) {
            claims.claim("loja_id", usuario.loja());
        }
        if (usuario.crf() != null) {
            claims.claim("crf", usuario.crf());
        }
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(chave.getKeyID()).build(), claims.build());
        try {
            token.sign(new RSASSASigner(chave));
        } catch (JOSEException erro) {
            throw new IllegalStateException("Falha ao assinar o token.", erro);
        }
        return token.serialize();
    }

    RSAKey chave() {
        return chave;
    }

    JWKSet chavesPublicas() {
        return new JWKSet(chave.toPublicJWK());
    }

    String emissor() {
        return emissor;
    }
}
