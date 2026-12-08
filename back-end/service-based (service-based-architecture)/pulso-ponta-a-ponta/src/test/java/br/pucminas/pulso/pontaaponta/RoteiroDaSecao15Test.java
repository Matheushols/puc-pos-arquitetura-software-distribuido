package br.pucminas.pulso.pontaaponta;

import br.pucminas.pulso.banco.Servico;
import br.pucminas.pulso.financeiro.agendamento.CobrancaJob;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static br.pucminas.pulso.banco.Servico.ACESSO;
import static br.pucminas.pulso.banco.Servico.AULAS;
import static br.pucminas.pulso.banco.Servico.FINANCEIRO;
import static br.pucminas.pulso.banco.Servico.MATRICULAS;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 15, step by step, against the four running services. Every expected value is the one in the document. */
class RoteiroDaSecao15Test {

    private static final long SAVASSI = 1;
    private static final long TRIMESTRAL_REDE = 2;
    private static final long SPINNING = 1;
    private static final String SEGREDO_DO_GATEWAY = "segredo-local-do-gateway";

    private static Pulso pulso;
    private final ObjectMapper json = new ObjectMapper();

    @BeforeAll
    static void subir() {
        pulso = Pulso.subir();
    }

    @AfterAll
    static void descer() {
        pulso.close();
    }

    @Test
    @DisplayName("Seção 15: um mês da Marina, da matrícula ao relatório que cruza as áreas")
    void umMesDaMarina() throws Exception {
        // 15.1: Marina enrolls on 10/11/2026 in the Trimestral Rede plan, Savassi as base unit.
        quando(2026, 11, 10, 9, 0);
        Resposta marina = cadastrarAluno("Marina Costa", "52998224725");
        long matriculaMarina = matricular(marina.id());
        assertThat(pulso.get(MATRICULAS, "/api/v1/matriculas/" + matriculaMarina).texto("status")).isEqualTo("ATIVA");
        assertThat(pulso.get(MATRICULAS, "/api/v1/matriculas/" + matriculaMarina).corpo().get("diaVencimento").asInt())
                .isEqualTo(10);

        // 15.5: Pedro, in the same plan, simulates cancelling right after paying the first fee.
        long matriculaPedro = matricular(cadastrarAluno("Pedro Alves", "11144477735").id());
        Resposta simulacao = pulso.get(MATRICULAS, "/api/v1/matriculas/" + matriculaPedro + "/simular-cancelamento");
        assertThat(simulacao.corpo().get("mensalidadesRestantes").asInt()).isEqualTo(2);
        assertThat(simulacao.corpo().get("valorRestante").decimalValue()).isEqualByComparingTo("239.80");
        assertThat(simulacao.corpo().get("multa").decimalValue()).isEqualByComparingTo("47.96");

        List<Long> turma = new ArrayList<>();
        for (int i = 1; i <= 22; i++) {
            turma.add(cadastrarAluno("Aluno " + i, "%011d".formatted(90_000 + i)).id());
            matricular(turma.get(i - 1));
        }
        long spinning = pulso.post(AULAS, "/api/v1/aulas", """
                {"modalidadeId":%d,"unidadeId":%d,"professor":"Carla","inicio":"2026-12-12T09:00:00-03:00","capacidade":20}"""
                .formatted(SPINNING, SAVASSI)).id();

        // Fee 1 was paid on enrollment; fee 2 (10/12) is created by the scheduler on 30/11.
        rodarFinanceiro(LocalDate.of(2026, 11, 30));
        JsonNode mensalidades = pulso.get(FINANCEIRO, "/api/v1/mensalidades?alunoId=" + marina.id()).corpo();
        assertThat(mensalidades).hasSize(2);
        assertThat(mensalidades.get(0).get("status").asText()).isEqualTo("PAGA");
        assertThat(mensalidades.get(1).get("vencimento").asText()).isEqualTo("2026-12-10");
        long mensalidade2 = mensalidades.get(1).get("id").asLong();

        // 15.2: reservations open on Thursday 10/12 at 9h; the 20 spots are gone by 9h04.
        List<Long> confirmadas = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            quando(2026, 12, 10, 9, i / 5);
            Resposta reserva = reservar(spinning, turma.get(i));
            assertThat(reserva.texto("status")).isEqualTo("CONFIRMADA");
            confirmadas.add(reserva.id());
        }
        quando(2026, 12, 10, 9, 5);
        Resposta joao = reservar(spinning, turma.get(20));
        quando(2026, 12, 10, 9, 12);
        Resposta ana = reservar(spinning, turma.get(21));
        assertThat(List.of(joao.texto("status"), joao.texto("posicaoFila"), ana.texto("posicaoFila")))
                .containsExactly("EM_FILA", "1", "2");

        // Friday 11/12, 20h: 13 hours before, no penalty, and João gets the spot.
        rodarFinanceiro(LocalDate.of(2026, 12, 11));
        quando(2026, 12, 11, 20, 0);
        Resposta primeiro = pulso.delete(AULAS, "/api/v1/reservas/" + confirmadas.get(0));
        assertThat(primeiro.corpo().get("contouFalta").asBoolean()).isFalse();
        assertThat(primeiro.corpo().get("promovida").get("id").asLong()).isEqualTo(joao.id());
        assertThat(pulso.get(AULAS, "/api/v1/reservas/" + ana.id()).texto("posicaoFila")).isEqualTo("1");

        // Saturday 12/12, 8h20: 40 minutes before, it counts as an absence, and Ana gets the spot.
        rodarFinanceiro(LocalDate.of(2026, 12, 12));
        quando(2026, 12, 12, 8, 20);
        Resposta segundo = pulso.delete(AULAS, "/api/v1/reservas/" + confirmadas.get(1));
        assertThat(segundo.corpo().get("reserva").get("status").asText()).isEqualTo("CANCELADA_TARDE");
        assertThat(segundo.corpo().get("contouFalta").asBoolean()).isTrue();
        assertThat(segundo.corpo().get("promovida").get("id").asLong()).isEqualTo(ana.id());

        // 15.3, the day before: 15/12 is the 5th day late, so the turnstile lets her in with a warning (T19).
        for (int dia = 13; dia <= 15; dia++) {
            rodarFinanceiro(LocalDate.of(2026, 12, dia));
        }
        quando(2026, 12, 15, 7, 10);
        Resposta vespera = catraca(marina, "PAM-01");
        assertThat(vespera.corpo().get("liberar").asBoolean()).isTrue();
        assertThat(vespera.texto("aviso")).isEqualTo("MENSALIDADE_EM_ATRASO");

        // 15.3: Wednesday 16/12, the 6th day late opens a block. With Aulas down the turnstile answers the same (T29).
        rodarFinanceiro(LocalDate.of(2026, 12, 16));
        pulso.desligar(AULAS);
        quando(2026, 12, 16, 7, 10);
        Resposta negada = catraca(marina, "PAM-01");
        assertThat(negada.status()).isEqualTo(200);
        assertThat(negada.corpo()).isEqualTo(json.readTree("""
                {
                  "liberar": false,
                  "motivo": "INADIMPLENCIA",
                  "mensagemVisor": "Procure a recepção",
                  "aluno": { "id": %d, "primeiroNome": "Marina" },
                  "modo": "ONLINE"
                }""".formatted(marina.id())));

        // 15.6: one SQL query across three schemas finds who came in during the tolerance and is now blocked.
        JsonNode relatorio = pulso.get(FINANCEIRO,
                "/api/v1/relatorios/inadimplentes-frequentes?de=2026-12-01&ate=2026-12-31").corpo();
        assertThat(relatorio).hasSize(1);
        assertThat(relatorio.get(0).get("nome").asText()).isEqualTo("Marina Costa");
        assertThat(relatorio.get(0).get("passagensLiberadas").asLong()).isEqualTo(1);

        // 15.4: Friday 18/12 at noon, the gateway reports the payment: 8 days late, 119.90 + 2.40 + 0.32.
        rodarFinanceiro(LocalDate.of(2026, 12, 17));
        rodarFinanceiro(LocalDate.of(2026, 12, 18));
        quando(2026, 12, 18, 12, 0);
        String aviso = """
                { "idExterno": "gw_7f3a91", "mensalidadeId": %d, "pagoEm": "2026-12-18", "valor": 122.62 }"""
                .formatted(mensalidade2);
        Resposta pagamento = webhook(aviso);
        assertThat(pagamento.status()).isEqualTo(200);
        assertThat(pagamento.corpo().get("multa").decimalValue()).isEqualByComparingTo("2.40");
        assertThat(pagamento.corpo().get("juros").decimalValue()).isEqualByComparingTo("0.32");
        assertThat(pagamento.corpo().get("total").decimalValue()).isEqualByComparingTo("122.62");

        // Nobody told Acesso: at 18h30 it reads the view, already updated, and Marina comes in at Savassi (T24).
        quando(2026, 12, 18, 18, 30);
        Resposta entrada = catraca(marina, "SAV-01");
        assertThat(entrada.corpo().get("liberar").asBoolean()).isTrue();
        assertThat(entrada.texto("mensagemVisor")).isEqualTo("Bom treino, Marina!");
        assertThat(entrada.corpo().has("aviso")).isFalse();

        // The same notice again: recognised by idExterno, 200 and nothing recorded (T26).
        Resposta repetido = webhook(aviso);
        assertThat(repetido.status()).isEqualTo(200);
        assertThat(repetido.corpo().get("repetido").asBoolean()).isTrue();
        assertThat(repetido.id()).isEqualTo(pagamento.id());
    }

    private Resposta cadastrarAluno(String nome, String cpf) {
        Resposta aluno = pulso.post(MATRICULAS, "/api/v1/alunos", """
                {"nome":"%s","cpf":"%s","email":"aluno@exemplo.com","telefone":"31999990000","nascimento":"1995-04-12"}"""
                .formatted(nome, cpf));
        assertThat(aluno.status()).isEqualTo(201);
        return aluno;
    }

    private long matricular(long aluno) {
        Resposta matricula = pulso.post(MATRICULAS, "/api/v1/matriculas", """
                {"alunoId":%d,"planoId":%d,"unidadeBaseId":%d}""".formatted(aluno, TRIMESTRAL_REDE, SAVASSI));
        assertThat(matricula.status()).isEqualTo(201);
        return matricula.id();
    }

    private Resposta reservar(long aula, long aluno) {
        Resposta reserva = pulso.post(AULAS, "/api/v1/aulas/" + aula + "/reservas", "{\"alunoId\":%d}".formatted(aluno));
        assertThat(reserva.status()).as(reserva.corpo().toString()).isEqualTo(201);
        return reserva;
    }

    private Resposta catraca(Resposta aluno, String catraca) {
        return pulso.post(ACESSO, "/api/v1/acesso/verificacoes", """
                {"carteirinha":"%s","catraca":"%s"}""".formatted(aluno.texto("codigoCarteirinha"), catraca));
    }

    /** The daily run of the Financeiro scheduler, ten minutes after midnight. */
    private void rodarFinanceiro(LocalDate dia) {
        pulso.relogio.ajustar(dia.atTime(0, 10));
        pulso.bean(Servico.FINANCEIRO, CobrancaJob.class).executar();
    }

    /** What the payment gateway sends: HMAC-SHA256 over "timestamp.body" (section 17). */
    private Resposta webhook(String corpo) throws GeneralSecurityException {
        String timestamp = String.valueOf(pulso.relogio.instant().getEpochSecond());
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SEGREDO_DO_GATEWAY.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String assinatura = HexFormat.of().formatHex(mac.doFinal((timestamp + "." + corpo).getBytes(StandardCharsets.UTF_8)));
        return pulso.post(FINANCEIRO, "/api/v1/pagamentos/webhook", corpo,
                Map.of("X-Pulso-Timestamp", timestamp, "X-Pulso-Assinatura", "sha256=" + assinatura));
    }

    private static void quando(int ano, int mes, int dia, int hora, int minuto) {
        pulso.relogio.ajustar(LocalDateTime.of(ano, mes, dia, hora, minuto));
    }
}
