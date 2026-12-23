package br.coop.sol.plataforma.seguranca;

import br.coop.sol.plataforma.PropriedadesDoSol;
import br.coop.sol.plataforma.seguranca.UsuarioDoSol.Papel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Section 20: a stateless API with HTTP Basic, so there is no session cookie for CSRF to use. Joining is public, the
 * payment notice is checked by its HMAC signature, and the rest belongs to the operator unless stated here.
 */
@Configuration
class ConfiguracaoDeSeguranca {

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(Customizer.withDefaults())
                .authorizeHttpRequests(pedidos -> pedidos
                        .requestMatchers("/error", "/actuator/health/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/adesoes", "/api/pagamentos/avisos").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/usinas/*/geracao").hasRole(Papel.USINA.name())
                        // The controllers check that a subscriber only reaches their own data.
                        .requestMatchers(HttpMethod.GET, "/api/adesoes/*", "/api/demonstrativos/*/*")
                        .hasAnyRole(Papel.OPERADOR.name(), Papel.ASSINANTE.name())
                        .requestMatchers(HttpMethod.POST, "/api/adesoes/*/saida")
                        .hasAnyRole(Papel.OPERADOR.name(), Papel.ASSINANTE.name())
                        .anyRequest().hasRole(Papel.OPERADOR.name()))
                .build();
    }

    @Bean
    PasswordEncoder codificadorDeSenhas() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService usuarios(PropriedadesDoSol propriedades, PasswordEncoder codificador,
                                ObjectProvider<CredenciaisDeAssinantes> assinantes) {
        String senha = codificador.encode(PropriedadesDoSol.exigir(propriedades.senhaInicial(), "SENHA_INICIAL"));
        return login -> switch (login) {
            case "operador" -> UsuarioDoSol.daCooperativa(login, senha, Papel.OPERADOR);
            case "inversores" -> UsuarioDoSol.daCooperativa(login, senha, Papel.USINA);
            default -> assinantes.getObject().daUnidade(login)
                    .map(credencial -> UsuarioDoSol.assinante(login, credencial))
                    .orElseThrow(() -> new UsernameNotFoundException(login));
        };
    }
}
