package br.pucminas.navalha.modelo.excecoes;

/** Section 11.4: another booking took the slot between the choice and the confirmation. */
public class HorarioOcupadoException extends RegraNegocioException {

    public HorarioOcupadoException() {
        super("Este horário acabou de ser ocupado. Veja os horários disponíveis:");
    }
}
