package br.pucminas.chave;

import br.pucminas.chave.plataforma.migracoes.MigracoesDosModulos;
import br.pucminas.chave.plataforma.relogio.RelogioAjustavel;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Base of the tests that run the whole application on PostgreSQL. Every test starts with empty schemas, freshly
 * migrated, and with the clock frozen on 2027-01-04 at 09:00 in Belo Horizonte (section 18.2).
 */
@SpringBootTest
@Import(InfraDeTeste.class)
@ActiveProfiles("teste")
public abstract class TesteDeIntegracao {

    public static final ZoneId BELO_HORIZONTE = ZoneId.of("America/Sao_Paulo");

    @Autowired
    protected RelogioAjustavel relogio;

    @Autowired
    protected NotificadorFalso notificador;

    @Autowired
    private Flyway flyway;

    @BeforeEach
    void bancoVazioNoComecoDoExemplo() {
        MigracoesDosModulos.recriar(flyway);
        relogio.congelarEm(em("2027-01-04T09:00"));
        notificador.limpar();
    }

    /** "2027-01-04T09:00" in Belo Horizonte. */
    public static Instant em(String dataHoraLocal) {
        return LocalDateTime.parse(dataHoraLocal).atZone(BELO_HORIZONTE).toInstant();
    }

    protected void irPara(String dataHoraLocal) {
        relogio.congelarEm(em(dataHoraLocal));
    }

    protected LocalDate hoje() {
        return LocalDate.now(relogio);
    }
}
