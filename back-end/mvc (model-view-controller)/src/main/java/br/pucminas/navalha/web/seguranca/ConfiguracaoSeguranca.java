package br.pucminas.navalha.web.seguranca;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Section 18: the public pages are open, the panel needs a sign-in, registrations and commissions need the manager
 * profile. CSRF is on for every form and HTMX request; only the PIX webhook skips it, because it is signed with HMAC.
 */
@Configuration
class ConfiguracaoSeguranca {

    /** No inline script or style, so an injected {@code <script>} cannot run even if it escaped. */
    static final String POLITICA_DE_CONTEUDO = "default-src 'self'; script-src 'self'; style-src 'self'; "
            + "img-src 'self' data:; form-action 'self'; frame-ancestors 'none'; base-uri 'self'; object-src 'none'";

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(acesso -> acesso
                        .requestMatchers("/painel/login").permitAll()
                        .requestMatchers("/painel/servicos/**", "/painel/profissionais/**", "/painel/bloqueios/**",
                                "/painel/comissoes/**", "/painel/salao/**", "/painel/encaixes/**").hasRole("GERENTE")
                        .requestMatchers("/painel/**").authenticated()
                        .anyRequest().permitAll())
                .formLogin(login -> login
                        .loginPage("/painel/login")
                        .loginProcessingUrl("/painel/login")
                        .usernameParameter("email")
                        .passwordParameter("senha")
                        .defaultSuccessUrl("/painel/agenda", true)
                        .failureUrl("/painel/login?erro"))
                .logout(saida -> saida
                        .logoutUrl("/painel/sair")
                        .logoutSuccessUrl("/painel/login?saiu"))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/webhooks/**"))
                .headers(cabecalhos -> cabecalhos
                        .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_DE_CONTEUDO)));
        return http.build();
    }

    @Bean
    PasswordEncoder codificadorDeSenha() {
        return new BCryptPasswordEncoder();
    }
}
