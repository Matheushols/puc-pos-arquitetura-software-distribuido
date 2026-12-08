package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.IntegracaoTest;
import br.pucminas.pulso.financeiro.agendamento.CobrancaJob;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.negocio.VerificadorAssinatura;
import br.pucminas.pulso.financeiro.persistencia.BloqueioRepository;
import br.pucminas.pulso.financeiro.persistencia.MensalidadeRepository;
import br.pucminas.pulso.financeiro.persistencia.PagamentoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CobrancaApiTest extends IntegracaoTest {

    private static final long MARINA = 1042;
    private static final long MATRICULA = 7;
    private static final BigDecimal MENSAL = new BigDecimal("119.90");

    @Autowired
    private MensalidadeRepository mensalidades;
    @Autowired
    private PagamentoRepository pagamentos;
    @Autowired
    private BloqueioRepository bloqueios;
    @Autowired
    private CobrancaJob job;
    @Autowired
    private VerificadorAssinatura verificador;

    @Test
    @DisplayName("T28 (lado do Financeiro): a cobrança interna é idempotente: 201, depois 200, uma única mensalidade paga")
    void cobrancaInternaIdempotente() throws Exception {
        String pedido = """
                {"matriculaId":7,"alunoId":1042,"valor":119.90,"vencimento":"2026-11-10"}""";

        mvc.perform(post("/interno/cobrancas").contentType(MediaType.APPLICATION_JSON).content(pedido))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.status").value("PAGA"));
        mvc.perform(post("/interno/cobrancas").contentType(MediaType.APPLICATION_JSON).content(pedido))
                .andExpect(status().isOk());

        assertThat(mensalidades.count()).isEqualTo(1);
        assertThat(pagamentos.findAll()).singleElement()
                .satisfies(p -> assertThat(p.getOrigem().name()).isEqualTo("ADESAO"));
    }

    @Test
    @DisplayName("RN19: no 5º dia de atraso ainda não bloqueia; no 6º bloqueia")
    void bloqueioNoSextoDia() {
        aberta(2, LocalDate.of(2026, 12, 10));

        rodarJobEm(LocalDate.of(2026, 12, 15));
        assertThat(bloqueios.findByAlunoIdAndFimIsNull(MARINA)).isEmpty();

        rodarJobEm(LocalDate.of(2026, 12, 16));
        assertThat(bloqueios.findByAlunoIdAndFimIsNull(MARINA)).isPresent();
        assertThat(mensalidades.findAll()).singleElement()
                .satisfies(m -> assertThat(m.getStatus().name()).isEqualTo("ATRASADA"));
    }

    @Test
    @DisplayName("T23 e T24: Marina paga com 8 dias de atraso pelo gateway, total 122,62, e o bloqueio cai na hora")
    void t23T24PagamentoComAtrasoDesbloqueia() throws Exception {
        Mensalidade segunda = aberta(2, LocalDate.of(2026, 12, 10));
        rodarJobEm(LocalDate.of(2026, 12, 16));
        relogio.ajustar(LocalDateTime.of(2026, 12, 18, 12, 0));

        webhook("gw_7f3a91", segunda.getId(), "2026-12-18", "122.62")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.multa").value(2.40))
                .andExpect(jsonPath("$.juros").value(0.32))
                .andExpect(jsonPath("$.total").value(122.62))
                .andExpect(jsonPath("$.repetido").value(false));

        assertThat(bloqueios.findByAlunoIdAndFimIsNull(MARINA)).isEmpty();
        assertThat(mensalidades.findById(segunda.getId()).orElseThrow().getStatus().name()).isEqualTo("PAGA");
    }

    @Test
    @DisplayName("T25: pagar uma de duas mensalidades atrasadas mantém o bloqueio")
    void t25UmaDeDuas() throws Exception {
        Mensalidade segunda = aberta(2, LocalDate.of(2026, 12, 10));
        aberta(3, LocalDate.of(2027, 1, 11));
        rodarJobEm(LocalDate.of(2027, 1, 20));
        relogio.ajustar(LocalDateTime.of(2027, 1, 20, 10, 0));

        mvc.perform(post("/api/v1/mensalidades/" + segunda.getId() + "/pagamentos"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origem").value("BALCAO"));

        assertThat(bloqueios.findByAlunoIdAndFimIsNull(MARINA)).isPresent();
    }

    @Test
    @DisplayName("T26: webhook repetido com o mesmo idExterno devolve 200 e grava um único pagamento")
    void t26WebhookRepetido() throws Exception {
        Mensalidade segunda = aberta(2, LocalDate.of(2026, 12, 10));
        relogio.ajustar(LocalDateTime.of(2026, 12, 10, 12, 0));

        webhook("gw_1", segunda.getId(), "2026-12-10", "119.90").andExpect(status().isOk());
        webhook("gw_1", segunda.getId(), "2026-12-10", "119.90")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repetido").value(true));

        assertThat(pagamentos.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("T27: webhook com assinatura inválida devolve 401 e não grava nada")
    void t27AssinaturaInvalida() throws Exception {
        Mensalidade segunda = aberta(2, LocalDate.of(2026, 12, 10));
        String corpo = aviso("gw_2", segunda.getId(), "2026-12-10", "119.90");

        mvc.perform(post("/api/v1/pagamentos/webhook").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Pulso-Timestamp", timestamp())
                        .header("X-Pulso-Assinatura", "sha256=" + "00".repeat(32)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Não autenticado"));
        mvc.perform(post("/api/v1/pagamentos/webhook").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());

        assertThat(pagamentos.count()).isZero();
    }

    @Test
    @DisplayName("Seção 17: aviso assinado há mais de 5 minutos é recusado")
    void avisoExpirado() throws Exception {
        Mensalidade segunda = aberta(2, LocalDate.of(2026, 12, 10));
        String corpo = aviso("gw_3", segunda.getId(), "2026-12-10", "119.90");
        String antigo = String.valueOf(relogio.instant().minusSeconds(301).getEpochSecond());

        mvc.perform(post("/api/v1/pagamentos/webhook").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Pulso-Timestamp", antigo)
                        .header("X-Pulso-Assinatura", "sha256=" + verificador.assinaturaDe(antigo, corpo)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Valor do aviso diferente do devido na data é recusado com 422")
    void valorDivergente() throws Exception {
        Mensalidade segunda = aberta(2, LocalDate.of(2026, 12, 10));
        relogio.ajustar(LocalDateTime.of(2026, 12, 18, 12, 0));

        webhook("gw_4", segunda.getId(), "2026-12-18", "119.90")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("O valor pago (119.90) difere do devido em 2026-12-18 (122.62)."));
    }

    @Test
    @DisplayName("T22 pelo balcão: vencimento no domingo, 10/01/2027, pago em 11/01 sem multa nem juros")
    void t22PeloBalcao() throws Exception {
        Mensalidade terceira = aberta(3, LocalDate.of(2027, 1, 10));
        relogio.ajustar(LocalDateTime.of(2027, 1, 11, 18, 0));

        mvc.perform(post("/api/v1/mensalidades/" + terceira.getId() + "/pagamentos"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.multa").value(0.00))
                .andExpect(jsonPath("$.total").value(119.90));
    }

    @Test
    @DisplayName("A lista de mensalidades mostra o valor atualizado para hoje")
    void valorAtualizado() throws Exception {
        aberta(2, LocalDate.of(2026, 12, 10));
        relogio.ajustar(LocalDateTime.of(2026, 12, 18, 9, 0));

        mvc.perform(get("/api/v1/mensalidades").param("alunoId", String.valueOf(MARINA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].diasDeAtraso").value(8))
                .andExpect(jsonPath("$[0].valorAtualizado").value(122.62));
    }

    private Mensalidade aberta(int numero, LocalDate vencimento) {
        return mensalidades.save(Mensalidade.aberta(MATRICULA, MARINA, numero, vencimento, MENSAL));
    }

    private void rodarJobEm(LocalDate dia) {
        relogio.ajustar(dia.atTime(0, 10));
        job.executar();
    }

    private ResultActions webhook(String idExterno, Long mensalidade, String pagoEm, String valor) throws Exception {
        String corpo = aviso(idExterno, mensalidade, pagoEm, valor);
        String timestamp = timestamp();
        return mvc.perform(post("/api/v1/pagamentos/webhook").contentType(MediaType.APPLICATION_JSON).content(corpo)
                .header("X-Pulso-Timestamp", timestamp)
                .header("X-Pulso-Assinatura", "sha256=" + verificador.assinaturaDe(timestamp, corpo)));
    }

    private String timestamp() {
        return String.valueOf(relogio.instant().getEpochSecond());
    }

    private static String aviso(String idExterno, Long mensalidade, String pagoEm, String valor) {
        return """
                {"idExterno":"%s","mensalidadeId":%d,"pagoEm":"%s","valor":%s}""".formatted(idExterno, mensalidade, pagoEm, valor);
    }
}
