package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.RelatorioComissoes;

import java.util.List;

public record ComissoesDTO(String mes, String mesFormatado, String mesAnterior, String mesSeguinte,
                           List<String> servicos, List<ComissaoDTO> linhas, String total) {

    public static ComissoesDTO de(RelatorioComissoes r) {
        return new ComissoesDTO(r.mes().toString(), Formatos.mes(r.mes()), r.mes().minusMonths(1).toString(),
                r.mes().plusMonths(1).toString(), r.servicos(), r.linhas().stream().map(ComissaoDTO::de).toList(),
                Formatos.moeda(r.totalComissoes()));
    }
}
