package br.pucminas.plantao;

import br.pucminas.plantao.modelo.dados.ItemTriagem;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Base of the tests that run the whole application on PostgreSQL. Every test starts on Friday 2026-12-18 at
 * 19:00 in Belo Horizonte, with the sample data of V3 and V4 freshly migrated.
 */
@SpringBootTest
@Import(InfraDeTeste.class)
@ActiveProfiles("teste")
public abstract class TesteDeIntegracao {

    protected static final UUID C1 = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    protected static final UUID C2 = UUID.fromString("00000000-0000-0000-0000-0000000000c2");

    private static final Map<String, String> PERFIL_POR_LOGIN = Map.of(
            "recepcao", "RECEPCAO", "enfermeiro", "ENFERMEIRO", "helena", "MEDICO", "otavio", "MEDICO",
            "coordenador", "COORDENADOR", "tv", "TV");

    @Autowired
    protected RelogioFalso relogio;

    @Autowired
    protected ConsultasDoPlantao consultas;

    @Autowired
    private Flyway flyway;

    @BeforeEach
    void bancoDeExemploAsDezenoveHoras() {
        flyway.clean();
        flyway.migrate();
        relogio.ajustar("2026-12-18T19:00");
    }

    @AfterEach
    void sairDaSessao() {
        SecurityContextHolder.clearContext();
    }

    /** Signs in as one of the sample users, as the login screen would. */
    protected void entrarComo(String login) {
        var autoridade = new SimpleGrantedAuthority("ROLE_" + PERFIL_POR_LOGIN.get(login));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(login, null, List.of(autoridade)));
    }

    protected void como(String login, Runnable acao) {
        como(login, () -> {
            acao.run();
            return null;
        });
    }

    protected <T> T como(String login, Supplier<T> acao) {
        entrarComo(login);
        try {
            return acao.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Visit id by ticket, for the patients of V4 still waiting for triage. */
    protected Map<String, UUID> atendimentosPorSenha() {
        return consultas.aguardandoTriagem().stream()
                .collect(Collectors.toMap(ItemTriagem::senha, ItemTriagem::atendimentoId));
    }
}
