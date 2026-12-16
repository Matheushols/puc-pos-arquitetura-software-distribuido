package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.api.erros.Problemas;
import br.pucminas.hospeda.dominio.DiariaReservada;
import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.Hospede;
import br.pucminas.hospeda.dominio.MinimoDeNoitesNaoAtingido;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.RegraMinimoNoites;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.negocio.ServicoReserva;
import br.pucminas.hospeda.persistencia.ChaveIdempotenciaRepository;
import br.pucminas.hospeda.persistencia.ParceiroRepository;
import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import br.pucminas.hospeda.plataforma.relogio.RelogioAjustavel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Section 20.1, controller level: HTTP codes, headers and Problem Details of the bookings, without a database.
 * The idempotency filter is the subject of IdempotenciaIT; here it is out of the way.
 */
@WebMvcTest(controllers = ReservasController.class)
@Import({Problemas.class, ReservasControllerTest.Relogio.class})
class ReservasControllerTest {

    private static final Parceiro VIAJE_MINAS = new Parceiro("viaje-minas", "Viaje Minas",
            Parceiro.TipoConsumidor.PARCEIRO, "BASICO", "x@exemplo.com", null);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ServicoReserva reservas;

    @MockitoBean
    private ParceiroRepository parceiros;

    @MockitoBean
    private ChaveIdempotenciaRepository chaves;

    @MockitoBean
    private TransactionTemplate transacao;

    @TestConfiguration
    @EnableConfigurationProperties(PropriedadesHospeda.class)
    static class Relogio {
        @Bean
        RelogioAjustavel relogio() {
            return new RelogioAjustavel(ZoneId.of("America/Sao_Paulo"));
        }
    }

    @BeforeEach
    void consumidor() {
        when(parceiros.buscar("viaje-minas")).thenReturn(Optional.of(VIAJE_MINAS));
    }

    @Test
    void consultaComEtagELinks() throws Exception {
        Reserva reserva = reserva();
        when(reservas.buscar(VIAJE_MINAS, "HSP-7K3QX9")).thenReturn(reserva);
        when(reservas.cancelamentoGratisAte(reserva))
                .thenReturn(OffsetDateTime.parse("2027-05-20T23:59:00-03:00"));

        mvc.perform(get("/v1/reservas/HSP-7K3QX9").header("X-Consumer-Username", "viaje-minas"))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"v1\""))
                .andExpect(jsonPath("$.total").value(2574.00))
                .andExpect(jsonPath("$._links.self.href").value("/v1/reservas/HSP-7K3QX9"))
                .andExpect(jsonPath("$._links.cancelamento.method").value("POST"))
                .andExpect(jsonPath("$.cancelamentoGratisAte").value("2027-05-20T23:59:00-03:00"));
    }

    @Test
    void semConsumidorResponde401ProblemDetails() throws Exception {
        mvc.perform(get("/v1/reservas/HSP-7K3QX9"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("https://api.hospeda.exemplo/problemas/nao-autenticado"));
    }

    @Test
    void patchSemIfMatchResponde428() throws Exception {
        when(reservas.buscar(VIAJE_MINAS, "HSP-7K3QX9")).thenReturn(reserva());

        mvc.perform(patch("/v1/reservas/HSP-7K3QX9").header("X-Consumer-Username", "viaje-minas")
                        .contentType("application/merge-patch+json").content("{\"hospede\": {\"telefone\": null}}"))
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.type").value("https://api.hospeda.exemplo/problemas/precondicao-obrigatoria"));
    }

    @Test
    void jsonMalformadoResponde400() throws Exception {
        mvc.perform(patch("/v1/reservas/HSP-7K3QX9").header("X-Consumer-Username", "viaje-minas")
                        .header("If-Match", "\"v1\"").contentType("application/json").content("{\"hospede\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://api.hospeda.exemplo/problemas/requisicao-invalida"))
                .andExpect(jsonPath("$.instance").value("/v1/reservas/HSP-7K3QX9"));
    }

    @Test
    void minimoDeNoitesVira422ComOMinimo() throws Exception {
        Estadia duasNoites = new Estadia(LocalDate.parse("2027-05-28"), LocalDate.parse("2027-05-30"));
        when(reservas.buscar(eq(VIAJE_MINAS), anyString())).thenThrow(new MinimoDeNoitesNaoAtingido(
                new RegraMinimoNoites(1L, LocalDate.parse("2027-05-27"), LocalDate.parse("2027-05-29"), 3),
                duasNoites));

        mvc.perform(get("/v1/reservas/HSP-7K3QX9").header("X-Consumer-Username", "viaje-minas"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.minimoNoites").value(3))
                .andExpect(jsonPath("$.title").value("Estadia abaixo do mínimo de noites"));
    }

    private static Reserva reserva() {
        Estadia estadia = new Estadia(LocalDate.parse("2027-05-27"), LocalDate.parse("2027-05-30"));
        Preco preco = Preco.de(List.of(
                new DiariaReservada(LocalDate.parse("2027-05-27"), new BigDecimal("780.00")),
                new DiariaReservada(LocalDate.parse("2027-05-28"), new BigDecimal("780.00")),
                new DiariaReservada(LocalDate.parse("2027-05-29"), new BigDecimal("780.00"))),
                new BigDecimal("10.00"));
        return Reserva.nova("HSP-7K3QX9", "viaje-minas", "pousada-serra-sao-jose", "SUI", estadia, 2,
                new Hospede("Ana Prado", "ana@exemplo.com", null, null, null), preco,
                Instant.parse("2027-05-10T17:02:31Z"));
    }
}
