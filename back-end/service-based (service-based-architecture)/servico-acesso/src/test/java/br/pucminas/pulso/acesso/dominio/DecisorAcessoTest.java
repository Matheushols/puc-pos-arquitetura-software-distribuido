package br.pucminas.pulso.acesso.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class DecisorAcessoTest {

    private static final long SAVASSI = 1;
    private static final long PAMPULHA = 2;
    private static final ZoneId BH = ZoneId.of("America/Sao_Paulo");
    /** Wednesday, 16/12/2026, 7h10. */
    private static final ZonedDateTime QUARTA_7H10 = LocalDateTime.of(2026, 12, 16, 7, 10).atZone(BH);

    private final DecisorAcesso decisor = new DecisorAcesso(Duration.ofMinutes(2));

    @Test
    @DisplayName("T15: plano Unidade (Savassi) na catraca da Pampulha é negado")
    void t15UnidadeNaoPermitida() {
        assertThat(decidir(aluno("ATIVA", "LIVRE", List.of(SAVASSI), false, true), PAMPULHA, QUARTA_7H10).motivo())
                .isEqualTo(Motivo.UNIDADE_NAO_PERMITIDA);
    }

    @Test
    @DisplayName("T16: plano Fora do Pico às 18h de terça é negado")
    void t16TercaAs18h() {
        ZonedDateTime terca18h = LocalDateTime.of(2026, 12, 15, 18, 0).atZone(BH);

        assertThat(decidir(foraDoPico(), SAVASSI, terca18h).motivo()).isEqualTo(Motivo.FORA_DO_HORARIO);
    }

    @Test
    @DisplayName("T17: plano Fora do Pico às 10h de sábado é negado")
    void t17SabadoAs10h() {
        ZonedDateTime sabado10h = LocalDateTime.of(2026, 12, 12, 10, 0).atZone(BH);

        assertThat(decidir(foraDoPico(), SAVASSI, sabado10h).motivo()).isEqualTo(Motivo.FORA_DO_HORARIO);
    }

    @Test
    @DisplayName("Fora do Pico: 6h00 libera, 16h59 libera, 17h00 nega")
    void limitesDoForaDoPico() {
        assertThat(decidir(foraDoPico(), SAVASSI, QUARTA_7H10.withHour(6).withMinute(0)).liberar()).isTrue();
        assertThat(decidir(foraDoPico(), SAVASSI, QUARTA_7H10.withHour(16).withMinute(59)).liberar()).isTrue();
        assertThat(decidir(foraDoPico(), SAVASSI, QUARTA_7H10.withHour(17).withMinute(0)).liberar()).isFalse();
    }

    @Test
    @DisplayName("T18: matrícula congelada é negada")
    void t18Congelada() {
        assertThat(decidir(aluno("CONGELADA", "LIVRE", List.of(SAVASSI, PAMPULHA), false, true), SAVASSI, QUARTA_7H10)
                .motivo()).isEqualTo(Motivo.MATRICULA_CONGELADA);
    }

    @Test
    @DisplayName("T19: 5º dia de atraso libera, com aviso para a recepção")
    void t19LiberaComAviso() {
        Decisao decisao = decidir(aluno("ATIVA", "LIVRE", List.of(SAVASSI, PAMPULHA), false, false), PAMPULHA, QUARTA_7H10);

        assertThat(decisao.liberar()).isTrue();
        assertThat(decisao.aviso()).isEqualTo(Aviso.MENSALIDADE_EM_ATRASO);
    }

    @Test
    @DisplayName("T20: 6º dia de atraso (bloqueio aberto) é negado por inadimplência")
    void t20Inadimplencia() {
        assertThat(decidir(aluno("ATIVA", "LIVRE", List.of(SAVASSI, PAMPULHA), true, false), PAMPULHA, QUARTA_7H10)
                .motivo()).isEqualTo(Motivo.INADIMPLENCIA);
    }

    @Test
    @DisplayName("T21: duas passagens liberadas em 1 minuto: a segunda é negada")
    void t21PassagemDupla() {
        SituacaoAcesso marina = aluno("ATIVA", "LIVRE", List.of(SAVASSI, PAMPULHA), false, true);
        Instant umMinutoAntes = QUARTA_7H10.minusMinutes(1).toInstant();
        Instant tresMinutosAntes = QUARTA_7H10.minusMinutes(3).toInstant();

        assertThat(decisor.decidir(Optional.of(marina), SAVASSI, QUARTA_7H10, Optional.of(umMinutoAntes)).motivo())
                .isEqualTo(Motivo.PASSAGEM_DUPLA);
        assertThat(decisor.decidir(Optional.of(marina), SAVASSI, QUARTA_7H10, Optional.of(tresMinutosAntes)).liberar())
                .isTrue();
    }

    @Test
    @DisplayName("RN12: para no primeiro motivo, na ordem (congelada vem antes de inadimplente)")
    void ordemDasVerificacoes() {
        assertThat(decidir(aluno("CONGELADA", "FORA_DO_PICO", List.of(SAVASSI), true, false), PAMPULHA,
                QUARTA_7H10.withHour(20)).motivo()).isEqualTo(Motivo.MATRICULA_CONGELADA);
        assertThat(decidir(aluno("ATIVA", "FORA_DO_PICO", List.of(SAVASSI), true, false), SAVASSI,
                QUARTA_7H10.withHour(20)).motivo()).isEqualTo(Motivo.FORA_DO_HORARIO);
    }

    @Test
    @DisplayName("Carteirinha desconhecida ou sem matrícula vigente é negada")
    void semAlunoOuSemMatricula() {
        assertThat(decisor.decidir(Optional.empty(), SAVASSI, QUARTA_7H10, Optional.empty()).motivo())
                .isEqualTo(Motivo.CARTEIRINHA_DESCONHECIDA);
        assertThat(decidir(aluno(null, null, List.of(), false, true), SAVASSI, QUARTA_7H10).motivo())
                .isEqualTo(Motivo.MATRICULA_INATIVA);
    }

    private Decisao decidir(SituacaoAcesso aluno, long unidade, ZonedDateTime agora) {
        return decisor.decidir(Optional.of(aluno), unidade, agora, Optional.empty());
    }

    private static SituacaoAcesso foraDoPico() {
        return aluno("ATIVA", "FORA_DO_PICO", List.of(SAVASSI), false, true);
    }

    private static SituacaoAcesso aluno(String status, String faixa, List<Long> unidades, boolean bloqueado,
                                        boolean emDia) {
        return new SituacaoAcesso(1042L, "Marina", "0000001042", status, faixa, unidades, bloqueado, emDia);
    }
}
