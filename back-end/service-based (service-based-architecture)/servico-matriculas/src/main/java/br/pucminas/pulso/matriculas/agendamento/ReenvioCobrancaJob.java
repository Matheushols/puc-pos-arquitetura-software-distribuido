package br.pucminas.pulso.matriculas.agendamento;

import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.negocio.ServicoMatricula;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Section 10: retries the first charge every minute while Financeiro has not confirmed it. */
@Component
public class ReenvioCobrancaJob {

    private final ServicoMatricula servicoMatricula;

    public ReenvioCobrancaJob(ServicoMatricula servicoMatricula) {
        this.servicoMatricula = servicoMatricula;
    }

    @Scheduled(fixedDelayString = "${pulso.agendamento.reenvio-cobranca-ms:60000}")
    public void reenviar() {
        for (Matricula matricula : servicoMatricula.aguardandoCobranca()) {
            servicoMatricula.ativarSeCobrada(matricula);
        }
    }
}
