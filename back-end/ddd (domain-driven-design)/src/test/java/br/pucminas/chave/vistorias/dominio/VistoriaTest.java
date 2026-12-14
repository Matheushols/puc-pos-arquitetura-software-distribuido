package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.Pessoas;
import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.linguagem.vistorias.VistoriaDeSaidaConcluida;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VistoriaTest {

    private static final Instant ENTRADA = Instant.parse("2027-01-14T13:00:00Z");
    private static final Instant SAIDA = Instant.parse("2028-07-15T13:00:00Z");

    private final ContratoId contrato = ContratoId.novo();
    private final Vistoria entrada = Vistoria.agendarEntrada(contrato, Pessoas.CARLA, LocalDate.of(2027, 1, 15));
    private final Vistoria saida = Vistoria.agendarSaida(contrato, Pessoas.CARLA, LocalDate.of(2028, 7, 15));

    VistoriaTest() {
        entrada.concluir(List.of(
                new Ambiente("Quarto", List.of(new ItemVistoriado("parede", EstadoItem.BOM, null),
                        new ItemVistoriado("piso", EstadoItem.BOM, null))),
                new Ambiente("Sala", List.of(new ItemVistoriado("janela", EstadoItem.DANIFICADO, "vidro trincado")))),
                "paulo", null, ENTRADA);
    }

    private Reparo pintura() {
        return saida.apontarReparo(entrada, "Quarto", "parede", EstadoItem.DANIFICADO, "pintura da parede do quarto",
                Dinheiro.de("450.00"), SAIDA);
    }

    private List<Ambiente> ambientesDaSaida() {
        return List.of(new Ambiente("Quarto", List.of(new ItemVistoriado("parede", EstadoItem.DANIFICADO, "manchas"),
                new ItemVistoriado("piso", EstadoItem.DESGASTE_NATURAL, null))));
    }

    @Test
    void entradaFicaAgendadaParaODiaAnteriorAoInicio() {
        assertThat(entrada.agendadaPara()).isEqualTo(LocalDate.of(2027, 1, 14));
    }

    @Test
    void rnV01SaidaExigeEntradaConcluida() {
        Vistoria entradaAberta = Vistoria.agendarEntrada(contrato, Pessoas.CARLA, LocalDate.of(2027, 1, 15));

        assertThatThrownBy(() -> saida.concluir(ambientesDaSaida(), "paulo", entradaAberta, SAIDA))
                .isInstanceOf(EntradaNaoConcluida.class);
    }

    @Test
    void rnV02DesgasteNaturalNaoViraReparo() {
        assertThatThrownBy(() -> saida.apontarReparo(entrada, "Quarto", "piso", EstadoItem.DESGASTE_NATURAL,
                "piso riscado", Dinheiro.de("300.00"), SAIDA)).isInstanceOf(ReparoSemPiora.class);
    }

    @Test
    void rnV02ItemJaDanificadoNaEntradaNaoViraReparo() {
        assertThatThrownBy(() -> saida.apontarReparo(entrada, "Sala", "janela", EstadoItem.DANIFICADO,
                "trocar vidro", Dinheiro.de("200.00"), SAIDA)).isInstanceOf(ReparoSemPiora.class);
    }

    @Test
    void rnV02ItemQueNaoConstaDaEntradaNaoViraReparo() {
        assertThatThrownBy(() -> saida.apontarReparo(entrada, "Cozinha", "pia", EstadoItem.DANIFICADO,
                "pia", Dinheiro.de("200.00"), SAIDA)).isInstanceOf(ItemNaoVistoriadoNaEntrada.class);
    }

    @Test
    void saidaComReparoNaoContestadoLevaOReparoAoAcerto() {
        pintura();

        VistoriaDeSaidaConcluida concluida = saida.concluir(ambientesDaSaida(), "paulo", entrada, SAIDA).orElseThrow();

        assertThat(concluida.reparos()).singleElement()
                .satisfies(r -> assertThat(r.orcamento()).isEqualTo(Dinheiro.de("450.00")));
        assertThat(concluida.reparosContestados()).isZero();
    }

    @Test
    void t18ReparoContestadoFicaForaDoAcertoAteResolver() {
        Reparo reparo = pintura();
        saida.contestar(reparo.id(), Pessoas.CARLA, SAIDA.plus(Duration.ofDays(2)));

        VistoriaDeSaidaConcluida concluida = saida.concluir(ambientesDaSaida(), "paulo", entrada, SAIDA).orElseThrow();

        assertThat(concluida.reparos()).isEmpty();
        assertThat(concluida.reparosContestados()).isEqualTo(1);
        assertThat(saida.resolverContestacao(reparo.id(), true)).hasValueSatisfying(
                mantido -> assertThat(mantido.orcamento()).isEqualTo(Dinheiro.de("450.00")));
    }

    @Test
    void reparoCanceladoNaoGeraCobranca() {
        Reparo reparo = pintura();
        saida.contestar(reparo.id(), Pessoas.CARLA, SAIDA);
        saida.concluir(ambientesDaSaida(), "paulo", entrada, SAIDA);

        assertThat(saida.resolverContestacao(reparo.id(), false)).isEmpty();
    }

    @Test
    void rnV03ContestacaoDepoisDeCincoDiasEhRecusada() {
        Reparo reparo = pintura();

        Instant depoisDoPrazo = SAIDA.plus(Duration.ofDays(5)).plusSeconds(1);

        assertThatThrownBy(() -> saida.contestar(reparo.id(), Pessoas.CARLA, depoisDoPrazo))
                .isInstanceOf(PrazoDeContestacaoEncerrado.class);
    }

    @Test
    void soOInquilinoContesta() {
        Reparo reparo = pintura();

        assertThatThrownBy(() -> saida.contestar(reparo.id(), Pessoas.ANTONIO, SAIDA))
                .isInstanceOf(AcessoNegado.class);
    }

    @Test
    void vistoriaConcluidaNaoMuda() {
        saida.concluir(ambientesDaSaida(), "paulo", entrada, SAIDA);

        assertThatThrownBy(this::pintura).isInstanceOf(VistoriaJaConcluida.class);
    }
}
