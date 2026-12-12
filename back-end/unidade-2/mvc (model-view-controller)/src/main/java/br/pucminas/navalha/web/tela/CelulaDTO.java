package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.CelulaAgenda;

import java.util.List;

public record CelulaDTO(String classeCss, String rotulo, List<LinhaAgendaDTO> agendamentos) {

    public static CelulaDTO de(CelulaAgenda c) {
        String rotulo = switch (c.tipo()) {
            case PAUSA -> "Pausa";
            case BLOQUEIO -> c.motivo();
            default -> "";
        };
        return new CelulaDTO(Rotulos.classe(c.tipo()), rotulo, c.agendamentos().stream().map(LinhaAgendaDTO::de).toList());
    }
}
