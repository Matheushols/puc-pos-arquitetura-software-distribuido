package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Aula;
import br.pucminas.pulso.aulas.dominio.HorarioDoPlano;
import br.pucminas.pulso.aulas.dominio.SituacaoParaReserva;
import br.pucminas.pulso.aulas.negocio.erros.ReservaNaoPermitidaException;
import br.pucminas.pulso.aulas.negocio.erros.ReservasSuspensasException;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** RN06, RN07 and RN11: who may book this class now. Pure Java. */
public final class RegrasDeReserva {

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private RegrasDeReserva() {
    }

    public static void validar(Optional<SituacaoParaReserva> aluno, Aula aula, Instant agora, ZoneId fusoDaUnidade,
                               Optional<Instant> penalidadeAte) {
        if (!aula.reservaAberta(agora)) {
            throw naoPermitida("a reserva abre 48 horas antes do início e fecha no início da aula.");
        }
        SituacaoParaReserva situacao = aluno.filter(SituacaoParaReserva::matriculaAtiva)
                .orElseThrow(() -> naoPermitida("o aluno não tem matrícula ativa."));
        if (situacao.bloqueadoFinanceiro()) {
            throw new ReservasSuspensasException("Reservas suspensas: há bloqueio por inadimplência.");
        }
        if (penalidadeAte.isPresent()) {
            throw new ReservasSuspensasException("Reservas suspensas por faltas até "
                    + DATA_HORA.format(penalidadeAte.get().atZone(fusoDaUnidade)) + ".");
        }
        if (!situacao.permiteUnidade(aula.getUnidadeId())) {
            throw naoPermitida("o plano só vale na unidade de origem.");
        }
        if (!HorarioDoPlano.permite(situacao.faixaHorario(), aula.getInicio().atZone(fusoDaUnidade))) {
            throw naoPermitida("a aula começa fora do horário do plano.");
        }
    }

    private static ReservaNaoPermitidaException naoPermitida(String motivo) {
        return new ReservaNaoPermitidaException("Reserva não permitida: " + motivo);
    }
}
