package br.pucminas.pulso.matriculas.persistencia;

import br.pucminas.pulso.matriculas.dominio.Abrangencia;
import br.pucminas.pulso.matriculas.dominio.FaixaHorario;
import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.Plano;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

/** Matriculas' side of the internal contract POST /interno/cobrancas (section 18.1). */
class FinanceiroClientTest {

    /** Same JSON settings as the application: dates as ISO text. */
    private final RestClient.Builder construtor = RestClient.builder().baseUrl("http://financeiro")
            .messageConverters(conversores -> conversores.addFirst(
                    new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build())));
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(construtor).build();
    private final FinanceiroClient cliente = new FinanceiroClient(construtor.build());

    private final Matricula matricula = Matricula.nova(1042L, new Plano("Trimestral Rede", new BigDecimal("119.90"), 3,
            Abrangencia.REDE, FaixaHorario.LIVRE, Set.of(1L)), 1L, LocalDate.of(2026, 11, 10));

    @Test
    @DisplayName("Envia matrícula, aluno, valor e vencimento da primeira mensalidade")
    void enviaOContrato() {
        servidor.expect(requestTo("http://financeiro/interno/cobrancas"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"alunoId":1042,"valor":119.90,"vencimento":"2026-11-10"}"""))
                .andRespond(withStatus(HttpStatus.CREATED));

        assertThat(cliente.gerarPrimeiraCobranca(matricula)).isTrue();
        servidor.verify();
    }

    @Test
    @DisplayName("200 de uma repetição também confirma: a rota é idempotente")
    void repeticaoConfirma() {
        servidor.expect(requestTo("http://financeiro/interno/cobrancas")).andRespond(withStatus(HttpStatus.OK));

        assertThat(cliente.gerarPrimeiraCobranca(matricula)).isTrue();
    }

    @Test
    @DisplayName("Erro do Financeiro não derruba a matrícula: ela só continua aguardando")
    void erroNaoConfirma() {
        servidor.expect(requestTo("http://financeiro/interno/cobrancas"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(cliente.gerarPrimeiraCobranca(matricula)).isFalse();
    }
}
