package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.HorarioLivre;

import java.time.LocalDate;

/** One free start in the list: the time, the ISO start sent to the confirmation, and who is free. */
public record HorarioLivreDTO(String hora, String inicio, String profissionais) {

    public static HorarioLivreDTO de(LocalDate dia, HorarioLivre horario) {
        return new HorarioLivreDTO(Formatos.hora(horario.hora()), dia.atTime(horario.hora()).toString(),
                Formatos.juntarComOu(horario.profissionais()));
    }
}
