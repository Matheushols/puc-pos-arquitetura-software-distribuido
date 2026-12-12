package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.modelo.dados.ComissaoProfissional;
import br.pucminas.navalha.modelo.dados.RelatorioComissoes;
import br.pucminas.navalha.modelo.entidades.StatusAgendamento;
import br.pucminas.navalha.modelo.servicos.CalculadoraComissao.Atendimento;
import br.pucminas.navalha.modelo.servicos.CalculadoraComissao.Participante;
import br.pucminas.navalha.modelo.servicos.CalculadoraComissao.ServicoDoRelatorio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.CANCELADO;
import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.CONCLUIDO;
import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.FALTA;
import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraComissaoTest {

    private static final List<ServicoDoRelatorio> SERVICOS = List.of(
            new ServicoDoRelatorio(1, "Corte"), new ServicoDoRelatorio(2, "Barba"),
            new ServicoDoRelatorio(3, "Corte + barba"), new ServicoDoRelatorio(4, "Pigmentação"));
    private static final BigDecimal[] PRECOS = {
            new BigDecimal("50.00"), new BigDecimal("35.00"), new BigDecimal("75.00"), new BigDecimal("60.00")};

    @Test
    @DisplayName("T17: comissões de dezembro do exemplo, 3.677,50, 2.295,00 e 2.887,00")
    void comissoesDeDezembro() {
        List<Atendimento> atendimentos = new ArrayList<>();
        concluidos(atendimentos, 1, 60, 25, 40, 8);
        concluidos(atendimentos, 2, 45, 30, 20, 5);
        concluidos(atendimentos, 3, 70, 10, 35, 12);
        atendimentos.add(new Atendimento(3, 3, FALTA, new BigDecimal("75.00"), new BigDecimal("22.50")));
        atendimentos.add(new Atendimento(1, 1, FALTA, new BigDecimal("50.00"), BigDecimal.ZERO));
        atendimentos.add(new Atendimento(2, 1, CANCELADO, new BigDecimal("50.00"), BigDecimal.ZERO));

        RelatorioComissoes relatorio = CalculadoraComissao.calcular(YearMonth.of(2026, 12), SERVICOS, List.of(
                new Participante(1, "Rafael", new BigDecimal("50.00")),
                new Participante(2, "Thiago", new BigDecimal("45.00")),
                new Participante(3, "Marcos", new BigDecimal("40.00"))), atendimentos);

        ComissaoProfissional rafael = relatorio.linhas().get(0);
        assertThat(rafael.quantidades()).containsExactly(60L, 25L, 40L, 8L);
        assertThat(rafael.concluidos()).isEqualByComparingTo("7355.00");
        assertThat(rafael.comissao()).isEqualByComparingTo("3677.50");

        ComissaoProfissional thiago = relatorio.linhas().get(1);
        assertThat(thiago.base()).isEqualByComparingTo("5100.00");
        assertThat(thiago.comissao()).isEqualByComparingTo("2295.00");

        ComissaoProfissional marcos = relatorio.linhas().get(2);
        assertThat(marcos.concluidos()).isEqualByComparingTo("7195.00");
        assertThat(marcos.sinaisRetidos()).isEqualByComparingTo("22.50");
        assertThat(marcos.base()).isEqualByComparingTo("7217.50");
        assertThat(marcos.comissao()).isEqualByComparingTo("2887.00");

        assertThat(relatorio.totalComissoes()).isEqualByComparingTo("8859.50");
    }

    private static void concluidos(List<Atendimento> lista, long profissional, int... quantidadesPorServico) {
        for (int servico = 0; servico < quantidadesPorServico.length; servico++) {
            for (int i = 0; i < quantidadesPorServico[servico]; i++) {
                lista.add(new Atendimento(profissional, servico + 1, StatusAgendamento.CONCLUIDO, PRECOS[servico],
                        BigDecimal.ZERO));
            }
        }
    }
}
