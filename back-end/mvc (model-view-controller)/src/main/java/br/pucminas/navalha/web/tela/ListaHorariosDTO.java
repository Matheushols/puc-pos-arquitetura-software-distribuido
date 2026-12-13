package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.HorariosDoDia;

import java.util.List;

/** The fragment {@code publico/horarios :: lista}, used on the full page and alone for HTMX (section 9.2). */
public record ListaHorariosDTO(String slug, String servico, String prof, String dia, String diaFormatado,
                               List<HorarioLivreDTO> horarios, String aviso) {

    public static ListaHorariosDTO de(String slug, long servico, String prof, HorariosDoDia horarios) {
        return new ListaHorariosDTO(slug, String.valueOf(servico), prof, horarios.dia().toString(),
                Formatos.dataLonga(horarios.dia()),
                horarios.horarios().stream().map(h -> HorarioLivreDTO.de(horarios.dia(), h)).toList(),
                horarios.aviso());
    }

    public boolean vazia() {
        return horarios.isEmpty();
    }
}
