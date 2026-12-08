package br.pucminas.pulso.matriculas.persistencia;

import br.pucminas.pulso.matriculas.dominio.Matricula;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The only call between services (section 10): Financeiro creates the first monthly fee, already paid.
 * The call is idempotent on Financeiro's side, so repeating it after a failure never charges twice.
 */
@Component
public class FinanceiroClient {

    private static final Logger LOG = LoggerFactory.getLogger(FinanceiroClient.class);

    private final RestClient financeiro;

    public FinanceiroClient(RestClient financeiro) {
        this.financeiro = financeiro;
    }

    /** Returns false when Financeiro did not confirm, so the enrollment keeps waiting for the retry job. */
    public boolean gerarPrimeiraCobranca(Matricula matricula) {
        CobrancaInicial cobranca = new CobrancaInicial(matricula.getId(), matricula.getAlunoId(),
                matricula.getPlano().getValorMensal(), matricula.getInicio());
        try {
            financeiro.post().uri("/interno/cobrancas").body(cobranca).retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            LOG.warn("Financeiro não confirmou a cobrança da matrícula {}: {}", matricula.getId(), e.getMessage());
            return false;
        }
    }

    /** Body of POST /interno/cobrancas, the internal contract with Financeiro. */
    public record CobrancaInicial(Long matriculaId, Long alunoId, BigDecimal valor, LocalDate vencimento) {
    }
}
