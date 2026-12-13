package br.pucminas.plantao.modelo.entidades;

import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import br.pucminas.plantao.modelo.excecoes.TransicaoInvalidaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static br.pucminas.plantao.modelo.Exemplos.as;
import static br.pucminas.plantao.modelo.Exemplos.chegou;
import static br.pucminas.plantao.modelo.Exemplos.classificado;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 14: the life cycle of a visit, without database or screen. */
class AtendimentoTest {

    private final Consultorio c1 = consultorioLivre();

    @Test
    @DisplayName("Triagem laranja: entra na fila contando o tempo a partir do fim da triagem")
    void triagemColocaNaFila() {
        Atendimento p04 = classificado("P04", Cor.LARANJA, "19:10");

        assertThat(p04.getStatus()).isEqualTo(StatusAtendimento.AGUARDANDO);
        assertThat(p04.getEntradaNaCor()).isEqualTo(as("19:10"));
        assertThat(p04.minutosNaCor(as("19:25"))).isEqualTo(15);
        assertThat(p04.foraDoTempoAlvo(as("19:25"))).isTrue();
    }

    @Test
    @DisplayName("T09: vermelho na triagem vai para a sala de emergência, não para a fila")
    void t09VermelhoNaTriagem() {
        Atendimento vermelho = classificado("P12", Cor.VERMELHO, "19:40");

        assertThat(vermelho.getStatus()).isEqualTo(StatusAtendimento.SALA_DE_EMERGENCIA);
    }

    @Test
    @DisplayName("RN07: reclassificar para cor mais grave reinicia o tempo com o alvo da nova cor")
    void reclassificarParaMaisGraveReiniciaOTempo() {
        Atendimento p08 = classificado("P08", Cor.VERDE, "19:45");

        p08.reclassificar(Cor.LARANJA, "dor no peito piorou", "Enf. Paula", as("20:20"));

        assertThat(p08.getCor()).isEqualTo(Cor.LARANJA);
        assertThat(p08.getEntradaNaCor()).isEqualTo(as("20:20"));
        assertThat(p08.getReclassificacoes()).singleElement()
                .satisfies(r -> assertThat(r.getCorDe()).isEqualTo(Cor.VERDE));
    }

    @Test
    @DisplayName("T06: reclassificar para cor menos grave mantém o horário original na fila")
    void t06MenosGraveMantemOHorario() {
        Atendimento p06 = classificado("P06", Cor.AMARELO, "19:20");

        p06.reclassificar(Cor.VERDE, "melhorou após analgesia", "Enf. Paula", as("19:50"));

        assertThat(p06.getCor()).isEqualTo(Cor.VERDE);
        assertThat(p06.getEntradaNaCor()).isEqualTo(as("19:20"));
    }

    @Test
    @DisplayName("T07: reclassificar para vermelho tira da fila e envia para a sala de emergência")
    void t07ReclassificarParaVermelho() {
        Atendimento p08 = classificado("P08", Cor.VERDE, "19:45");

        p08.reclassificar(Cor.VERMELHO, "dor torácica com sudorese", "Enf. Paula", as("20:20"));

        assertThat(p08.getStatus()).isEqualTo(StatusAtendimento.SALA_DE_EMERGENCIA);
    }

    @Test
    @DisplayName("Reclassificação sem justificativa é recusada pelo modelo")
    void reclassificacaoSemJustificativa() {
        Atendimento p08 = classificado("P08", Cor.VERDE, "19:45");

        assertThatThrownBy(() -> p08.reclassificar(Cor.LARANJA, " ", "Enf. Paula", as("20:20")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("justificativa");
    }

    @Test
    @DisplayName("Chamar ocupa o consultório e encerrar libera")
    void chamarEEncerrar() {
        Atendimento p01 = classificado("P01", Cor.AMARELO, "19:02");

        p01.chamar(c1, as("19:02"));
        p01.registrarComparecimento();
        p01.encerrar(Desfecho.ALTA, as("19:27"));
        c1.liberar();

        assertThat(p01.getStatus()).isEqualTo(StatusAtendimento.ENCERRADO);
        assertThat(p01.getDesfecho()).isEqualTo(Desfecho.ALTA);
        assertThat(c1.getEstado()).isEqualTo(EstadoConsultorio.LIVRE);
    }

    @Test
    @DisplayName("T12: três chamadas com 2 minutos entre elas, sem comparecer, viram evasão")
    void t12TresChamadasSemComparecer() {
        Atendimento p05 = classificado("P05", Cor.AZUL, "19:15");
        RegrasDeChamada regras = RegrasDeChamada.PADRAO;

        p05.chamar(c1, as("21:27"));
        assertThatThrownBy(() -> p05.chamarNovamente(as("21:28"), regras))
                .hasMessageContaining("Aguarde");
        p05.chamarNovamente(as("21:29"), regras);
        assertThatThrownBy(() -> p05.registrarNaoComparecimento(as("21:31"), regras))
                .hasMessageContaining("3 vezes");
        p05.chamarNovamente(as("21:31"), regras);
        assertThatThrownBy(() -> p05.chamarNovamente(as("21:33"), regras))
                .hasMessageContaining("já foi chamado 3 vezes");
        p05.registrarNaoComparecimento(as("21:33"), regras);

        assertThat(p05.getStatus()).isEqualTo(StatusAtendimento.EVASAO);
        assertThat(p05.getDesfecho()).isEqualTo(Desfecho.EVASAO);
        assertThat(p05.getTentativasDeChamada()).isEqualTo(3);
    }

    @Test
    @DisplayName("Transições fora do diagrama da seção 14 são recusadas")
    void transicoesInvalidas() {
        Atendimento novo = chegou("P01");

        assertThatThrownBy(() -> novo.chamar(c1, as("19:00"))).isInstanceOf(TransicaoInvalidaException.class);
        assertThatThrownBy(() -> novo.reclassificar(Cor.AZUL, "x", "Enf.", as("19:00")))
                .isInstanceOf(TransicaoInvalidaException.class);
        assertThatThrownBy(() -> novo.encerrar(Desfecho.ALTA, as("19:00")))
                .isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    @DisplayName("Paciente que avisa que vai embora antes de ser chamado: evasão")
    void evasaoAntesDaChamada() {
        Atendimento p02 = classificado("P02", Cor.VERDE, "19:05");

        p02.encerrar(Desfecho.EVASAO, as("19:30"));

        assertThat(p02.getStatus()).isEqualTo(StatusAtendimento.EVASAO);
    }

    @Test
    @DisplayName("O consultório deslocado não chama; ao voltar, fica livre")
    void consultorioDeslocado() {
        c1.deslocar();

        assertThatThrownBy(() -> c1.ocupar(UUID.randomUUID())).hasMessageContaining("médico na emergência");
        c1.retornar();
        assertThat(c1.getEstado()).isEqualTo(EstadoConsultorio.LIVRE);
    }

    private static Consultorio consultorioLivre() {
        Consultorio consultorio = new Consultorio("Consultório 1");
        consultorio.abrir();
        return consultorio;
    }
}
