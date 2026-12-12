package br.pucminas.trilha.plataforma.seguranca;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

/** Section 19.1: signature (by the decoder), issuer, audience and expiry. The same rules in every service. */
public final class ValidacaoDoToken {

    private ValidacaoDoToken() {
    }

    public static OAuth2TokenValidator<Jwt> regras(String emissor, String publico) {
        OAuth2TokenValidator<Jwt> doPublico = token -> token.getAudience() != null && token.getAudience().contains(publico)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                "O token não é destinado à API da Trilha.", null));
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(emissor), doPublico);
    }
}
