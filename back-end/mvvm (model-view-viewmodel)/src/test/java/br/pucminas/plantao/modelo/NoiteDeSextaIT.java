package br.pucminas.plantao.modelo;

import br.pucminas.plantao.TesteDeIntegracao;
import br.pucminas.plantao.modelo.dados.DadosTriagem;
import br.pucminas.plantao.modelo.dados.IndicadorCor;
import br.pucminas.plantao.modelo.dados.IndicadoresPlantao;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.Desfecho;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;
import java.util.UUID;

import static br.pucminas.plantao.modelo.Exemplos.SEXTA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.within;

/** Section 16 from end to end, on PostgreSQL: triage, calls and the indicators at the end of the night. */
class NoiteDeSextaIT extends TesteDeIntegracao {

    @Autowired
    ServicoAtendimento atendimento;

    @Autowired
    ServicoChamadas chamadas;

    private Map<String, UUID> ids;

    @Test
    @DisplayName("Seção 16: a fila das 20:20 e os indicadores da noite (T05, T17)")
    void noiteDeSexta() {
        ids = atendimentosPorSenha();

        triagem("19:02", "P01", Cor.AMARELO);
        chamar("19:02", C1, "P01");
        triagem("19:05", "P02", Cor.VERDE);
        chamar("19:05", C2, "P02");
        triagem("19:08", "P03", Cor.VERDE);
        triagem("19:10", "P04", Cor.LARANJA);
        triagem("19:15", "P05", Cor.AZUL);
        encerrar("19:18", C1);
        triagem("19:20", "P06", Cor.AMARELO);
        encerrar("19:22", C2);
        triagem("19:25", "P07", Cor.VERDE);
        chamar("19:25", C1, "P04");
        chamar("19:27", C2, "P06");
        triagem("19:45", "P08", Cor.VERDE);
        encerrar("19:50", C1);
        chamar("19:52", C1, "P03");
        triagem("19:55", "P09", Cor.AMARELO);
        triagem("20:05", "P10", Cor.VERDE);
        encerrar("20:10", C2);
        chamar("20:12", C2, "P09");
        triagem("20:15", "P11", Cor.LARANJA);
        relogio.ajustar(SEXTA + "T20:20");
        como("enfermeiro", () -> atendimento.reclassificar(ids.get("P08"), Cor.LARANJA, "dor no peito piorou"));

        assertThat(consultas.filaAtual()).extracting(ItemFila::senha)
                .containsExactly("P11", "P08", "P07", "P10", "P05");

        encerrar("20:35", C1);
        chamar("20:37", C1, "P11");
        encerrar("20:38", C2);
        chamar("20:40", C2, "P08");
        encerrar("21:05", C1);
        chamar("21:07", C1, "P07");
        encerrar("21:08", C2);
        chamar("21:10", C2, "P10");
        encerrar("21:25", C1);
        chamar("21:27", C1, "P05");
        encerrar("21:45", C1);
        encerrar("21:46", C2);

        assertThat(consultas.filaAtual()).isEmpty();
        IndicadoresPlantao indicadores = consultas.indicadores(SEXTA);
        assertThat(indicadores.atendidos()).isEqualTo(11);
        assertThat(indicadores.noPrazo()).isEqualTo(8);
        assertThat(indicadores.percentualNoPrazo()).isCloseTo(72.7, within(0.05));
        assertThat(indicadores.porCor()).extracting(IndicadorCor::cor, IndicadorCor::atendidos, IndicadorCor::noPrazo)
                .containsExactly(
                        tuple(Cor.LARANJA, 3, 0),
                        tuple(Cor.AMARELO, 3, 3),
                        tuple(Cor.VERDE, 4, 4),
                        tuple(Cor.AZUL, 1, 1));
        assertThat(indicadores.maiorEsperaMin()).isEqualTo(132);
    }

    private void triagem(String hora, String senha, Cor cor) {
        relogio.ajustar(SEXTA + "T" + hora);
        como("enfermeiro", () -> atendimento.classificar(ids.get(senha),
                new DadosTriagem("queixa de " + senha, SinaisVitais.nenhum(), cor)));
    }

    /** Every call of the night is "chamar próximo": the order of section 16 is the order of the queue. */
    private void chamar(String hora, UUID consultorio, String senhaEsperada) {
        relogio.ajustar(SEXTA + "T" + hora);
        String chamada = como("helena", () -> chamadas.chamarProximo(consultorio));
        assertThat(chamada).as("chamada das %s", hora).isEqualTo(senhaEsperada);
        como("helena", () -> chamadas.registrarComparecimento(consultorio));
    }

    private void encerrar(String hora, UUID consultorio) {
        relogio.ajustar(SEXTA + "T" + hora);
        como("helena", () -> chamadas.encerrar(consultorio, Desfecho.ALTA));
    }
}
