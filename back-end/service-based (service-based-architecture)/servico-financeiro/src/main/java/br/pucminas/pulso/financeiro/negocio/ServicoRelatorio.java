package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.dominio.InadimplenteFrequente;
import br.pucminas.pulso.financeiro.persistencia.RelatorioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** RF15: who is blocked and still came in while in the tolerance, so the front desk can talk to them first. */
@Service
public class ServicoRelatorio {

    private final RelatorioRepository relatorios;
    private final int diasTolerancia;
    private final String fuso;

    public ServicoRelatorio(RelatorioRepository relatorios,
                            @Value("${pulso.financeiro.dias-tolerancia-bloqueio}") int diasTolerancia,
                            @Value("${pulso.fuso-horario}") String fuso) {
        this.relatorios = relatorios;
        this.diasTolerancia = diasTolerancia;
        this.fuso = fuso;
    }

    @Transactional(readOnly = true)
    public List<InadimplenteFrequente> inadimplentesFrequentes(LocalDate de, LocalDate ate) {
        if (ate.isBefore(de)) {
            throw new PeriodoInvalidoException("O fim do período é anterior ao início.");
        }
        return relatorios.inadimplentesFrequentes(diasTolerancia, fuso, de, ate);
    }

    /** A report period that ends before it starts (400). */
    public static class PeriodoInvalidoException extends RuntimeException {

        PeriodoInvalidoException(String mensagem) {
            super(mensagem);
        }
    }
}
