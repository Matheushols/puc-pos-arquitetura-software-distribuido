package br.pucminas.navalha.modelo.excecoes;

/** RN01 and RN02: the start is off the 10-minute grid, outside the journey, or crosses a pause or a block. */
public class HorarioIndisponivelException extends RegraNegocioException {

    public HorarioIndisponivelException() {
        super("Este horário não está disponível. Veja os horários disponíveis:");
    }
}
