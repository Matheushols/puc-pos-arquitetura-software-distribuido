package br.pucminas.navalha.modelo.excecoes;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** RN03: the public page only books at least the salon's minimum notice ahead. */
public class AntecedenciaInsuficienteException extends RegraNegocioException {

    public AntecedenciaInsuficienteException(LocalTime primeiroHorario) {
        super("Escolha um horário a partir de " + primeiroHorario.format(DateTimeFormatter.ofPattern("HH:mm")) + ".");
    }
}
