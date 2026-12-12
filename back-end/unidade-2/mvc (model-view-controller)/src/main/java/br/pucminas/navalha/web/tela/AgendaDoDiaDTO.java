package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.AgendaDoDia;

import java.util.List;
import java.util.stream.IntStream;

/** Section 9.1, "Agenda do dia": columns per professional, rows of 10 minutes. */
public record AgendaDoDiaDTO(String dia, String diaFormatado, String diaAnterior, String diaSeguinte,
                             List<String> profissionais, List<LinhaDaGradeDTO> linhas, boolean gerente,
                             List<OpcaoDTO> servicos, List<OpcaoDTO> opcoesProfissionais) {

    public static AgendaDoDiaDTO de(AgendaDoDia a) {
        List<ColunaDTO> colunas = a.colunas().stream().map(ColunaDTO::de).toList();
        List<LinhaDaGradeDTO> linhas = IntStream.range(0, a.horas().size())
                .mapToObj(i -> new LinhaDaGradeDTO(Formatos.hora(a.horas().get(i)), a.horas().get(i).getMinute() == 0,
                        colunas.stream().map(c -> c.celulas().get(i)).toList()))
                .toList();
        return new AgendaDoDiaDTO(a.dia().toString(), Formatos.dataLonga(a.dia()), a.dia().minusDays(1).toString(),
                a.dia().plusDays(1).toString(), colunas.stream().map(ColunaDTO::profissional).toList(), linhas,
                a.gerente(),
                a.servicos().stream().map(s -> new OpcaoDTO(String.valueOf(s.id()), s.nome() + " (" + s.duracaoMin() + " min)")).toList(),
                a.profissionais().stream().map(p -> new OpcaoDTO(String.valueOf(p.id()), p.nome())).toList());
    }

    public boolean vazia() {
        return linhas.isEmpty();
    }
}
