package br.pucminas.plantao.seguranca;

import br.pucminas.plantao.ui.views.LoginView;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Section 18: every View declares its profiles with {@code @RolesAllowed}, and every command of the model checks
 * them again ({@code jsr250Enabled}). Vaadin brings the synchronizer token against CSRF.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(jsr250Enabled = true)
class ConfiguracaoSeguranca {

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http) throws Exception {
        PathPatternRequestMatcher.Builder caminho = PathPatternRequestMatcher.withDefaults();
        http.authorizeHttpRequests(pedidos -> pedidos
                .requestMatchers(caminho.matcher("/actuator/health"), caminho.matcher("/actuator/health/**"),
                        caminho.matcher("/css/**"))
                .permitAll());
        http.with(VaadinSecurityConfigurer.vaadin(), vaadin -> vaadin.loginView(LoginView.class));
        return http.build();
    }

    @Bean
    PasswordEncoder codificadorDeSenhas() {
        return new BCryptPasswordEncoder();
    }
}
