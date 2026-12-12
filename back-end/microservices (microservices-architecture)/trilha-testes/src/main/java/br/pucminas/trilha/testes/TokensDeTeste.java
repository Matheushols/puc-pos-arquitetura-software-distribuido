package br.pucminas.trilha.testes;

import br.pucminas.trilha.plataforma.seguranca.Perfis;
import br.pucminas.trilha.plataforma.seguranca.ValidacaoDoToken;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tokens shaped like Keycloak's (section 19.1): RS256, issuer of the realm, audience trilha-api and the realm roles in
 * realm_access. Services validate them with the same rules as in production, only with this test key.
 */
public final class TokensDeTeste {

    public static final String EMISSOR = "http://localhost:8180/realms/trilha";
    public static final String PUBLICO = "trilha-api";

    public static final String PAULO = "5f1c2a9e-3b7d-4c8a-9e21-7a4b6d0c1f01";
    public static final String BEATRIZ = "8d2e4f6a-1c3b-4a5d-8e7f-9a0b1c2d3e02";
    public static final String DIEGO = "3c4d5e6f-7a8b-4c9d-a0e1-f2a3b4c5d603";
    public static final String ADMIN = "0a1b2c3d-4e5f-4a6b-8c7d-8e9f0a1b2c04";

    private static final KeyPair CHAVES = gerarChaves();

    private TokensDeTeste() {
    }

    public static String aluno(String id, String nome) {
        return token(id, nome, List.of(Perfis.ALUNO), PUBLICO, EMISSOR, Instant.now().plusSeconds(300));
    }

    public static String aluno() {
        return aluno(UUID.randomUUID().toString(), "Aluno de Teste");
    }

    public static String beatriz() {
        return aluno(BEATRIZ, "Beatriz Souza");
    }

    public static String diego() {
        return aluno(DIEGO, "Diego Rocha");
    }

    public static String instrutor(String id, String nome) {
        return token(id, nome, List.of(Perfis.INSTRUTOR), PUBLICO, EMISSOR, Instant.now().plusSeconds(300));
    }

    public static String paulo() {
        return instrutor(PAULO, "Paulo Mendes");
    }

    public static String admin() {
        return token(ADMIN, "Administração Trilha", List.of(Perfis.ADMIN), PUBLICO, EMISSOR,
                Instant.now().plusSeconds(300));
    }

    /** What the confidential client trilha-servicos receives with client credentials. */
    public static String servico() {
        return token("service-account-trilha-servicos", "service-account-trilha-servicos", List.of(Perfis.SERVICO),
                PUBLICO, EMISSOR, Instant.now().plusSeconds(300));
    }

    public static String expirado() {
        return token(BEATRIZ, "Beatriz Souza", List.of(Perfis.ALUNO), PUBLICO, EMISSOR, Instant.now().minusSeconds(120));
    }

    public static String deOutroPublico() {
        return token(BEATRIZ, "Beatriz Souza", List.of(Perfis.ALUNO), "account", EMISSOR, Instant.now().plusSeconds(300));
    }

    public static String token(String id, String nome, List<String> perfis, String publico, String emissor,
                               Instant expiraEm) {
        JWTClaimsSet declaracoes = new JWTClaimsSet.Builder()
                .subject(id)
                .issuer(emissor)
                .audience(publico)
                .issueTime(Date.from(Instant.now().minusSeconds(5)))
                .expirationTime(Date.from(expiraEm))
                .claim("name", nome)
                .claim("preferred_username", nome.toLowerCase().replace(' ', '.'))
                .claim("realm_access", Map.of("roles", perfis))
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("teste").build(), declaracoes);
            jwt.sign(new RSASSASigner(CHAVES.getPrivate()));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The decoder of the chassis, with the test public key instead of Keycloak's JWKS. */
    public static JwtDecoder decodificador() {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withPublicKey((RSAPublicKey) CHAVES.getPublic()).build();
        decodificador.setJwtValidator(ValidacaoDoToken.regras(EMISSOR, PUBLICO));
        return decodificador;
    }

    private static KeyPair gerarChaves() {
        try {
            KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
            gerador.initialize(2048);
            return gerador.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
