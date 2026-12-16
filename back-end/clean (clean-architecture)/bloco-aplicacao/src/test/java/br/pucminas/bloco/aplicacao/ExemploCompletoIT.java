package br.pucminas.bloco.aplicacao;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

/**
 * Section 15 from end to end, through the API, the command line and the provider's webhook, on PostgreSQL:
 * December closed, charged, one late payment, two families after the same Saturday and the fee in the next
 * boleto.
 */
class ExemploCompletoIT extends TesteDeIntegracao {

    private static final String DEZEMBRO = "/api/v1/condominios/ipe/competencias/2026-12";

    @Test
    void dezembroNoEdificioIpeAmarelo() throws Exception {
        // 15.3: the API closes the month; the terminal finds it closed (same use case).
        Resposta fechamento = api(POST, DEZEMBRO + "/fechamento", SINDICO);
        assertThat(fechamento.status()).isEqualTo(201);
        assertThat(fechamento.corpo().get("totalRateado").decimalValue()).isEqualByComparingTo("20460.00");
        assertThat(fechamento.corpo().get("sobraParaFundo").decimalValue()).isEqualByComparingTo("0.12");
        assertThat(cota(fechamento.corpo(), "101")).isEqualTo("730.72");
        assertThat(cota(fechamento.corpo(), "1201")).isEqualTo("1461.43");
        assertThat(fechamento.corpo().get("cotas")).hasSize(24);

        Execucao denovo = cli(comTokenDoSindico("fechar-mes", "--condominio", "ipe", "--competencia", "2026-12"));
        assertThat(denovo.codigo()).isEqualTo(2);
        assertThat(denovo.erros()).contains("Competência 12/2026 já está fechada");

        Execucao contas = cli(comTokenDoSindico("prestacao-contas", "--condominio", "ipe", "--competencia",
                "2026-12"));
        assertThat(contas.codigo()).isZero();
        assertThat(contas.saida()).contains("Despesas ordinárias ........  R$ 18.600,00")
                .containsPattern("Crédito ao fundo \\.+ +R\\$ +1\\.860,12");

        // 15.4: 24 boletos registered with the provider, due on Tuesday 05/01/2027, and 24 notices.
        Execucao emissao = cli(comTokenDoSindico("emitir-cobrancas", "--condominio", "ipe", "--competencia",
                "2026-12"));
        assertThat(emissao.codigo()).isZero();
        assertThat(emissao.saida()).contains("24 boletos com vencimento em 05/01/2027, total R$ 20.460,12");
        assertThat(notificador.avisos()).hasSize(24);
        provedorDeBoletos.verify(24, postRequestedFor(urlEqualTo("/boletos")));

        // Everyone but the 504 pays on the due date.
        relogio.irPara("2027-01-05T10:00");
        for (String unidade : identificacoes()) {
            if (unidade.equals("504")) continue;
            JsonNode cobranca = cobrancaDeDezembro(unidade);
            assertThat(pagamento(cobranca.get("nossoNumero").asText(), "2027-01-05",
                    centavos(cobranca.get("total"))).status()).isEqualTo(200);
        }

        // 15.5: two families, one Saturday.
        Resposta do302 = api(POST, "/api/v1/unidades/" + unidade("302") + "/reservas", morador("302"),
                Map.of("area", "SALAO_FESTAS", "dia", "2027-01-16"));
        Resposta do1101 = api(POST, "/api/v1/unidades/" + unidade("1101") + "/reservas", morador("1101"),
                Map.of("area", "SALAO_FESTAS", "dia", "2027-01-16"));
        assertThat(do302.status()).isEqualTo(201);
        assertThat(do302.corpo().get("mensagem").asText())
                .isEqualTo("Salão reservado para 16/01. Taxa de R$ 150,00 no próximo boleto");
        assertThat(do1101.status()).isEqualTo(409);
        assertThat(do1101.corpo().get("detail").asText())
                .isEqualTo("O salão já está reservado em 16/01. Datas livres próximas: 17/01, 23/01");

        // T11 and T12: on 10/01 the 504 is in arrears, and may still book the barbecue area (RN09).
        relogio.irPara("2027-01-10T09:00");
        Resposta inadimplentes = api(GET, "/api/v1/condominios/ipe/inadimplentes", SINDICO);
        assertThat(inadimplentes.corpo().get("unidades")).singleElement()
                .satisfies(u -> assertThat(u.get("unidade").asText()).isEqualTo("504"));
        assertThat(api(POST, "/api/v1/unidades/" + unidade("504") + "/reservas", morador("504"),
                Map.of("area", "CHURRASQUEIRA", "dia", "2027-01-23")).status()).isEqualTo(201);

        // 15.4: the 504 pays on Wednesday 20/01, 15 days late: 730.72 + 14.61 + 3.65.
        relogio.irPara("2027-01-20T14:00");
        String boleto504 = cobrancaDeDezembro("504").get("nossoNumero").asText();
        Resposta pago = pagamento(boleto504, "2027-01-20", 74898);
        assertThat(pago.status()).isEqualTo(200);
        assertThat(pago.corpo().get("status").asText()).isEqualTo("PAGA_COM_ENCARGOS");
        assertThat(pago.corpo().get("multa").decimalValue()).isEqualByComparingTo("14.61");
        assertThat(pago.corpo().get("juros").decimalValue()).isEqualByComparingTo("3.65");
        // T10: the provider repeats the notice; nothing changes.
        Resposta repetido = pagamento(boleto504, "2027-01-20", 74898);
        assertThat(repetido.status()).isEqualTo(200);
        assertThat(repetido.corpo().get("resultado").asText()).isEqualTo("ja-paga");
        assertThat(api(GET, "/api/v1/condominios/ipe/inadimplentes", SINDICO).corpo().get("unidades")).isEmpty();

        Resposta prestacao = api(GET, DEZEMBRO + "/prestacao-de-contas", morador("302"));
        assertThat(prestacao.corpo().at("/arrecadacao/cobrancasPagas").asInt()).isEqualTo(24);
        assertThat(prestacao.corpo().at("/arrecadacao/encargosRecebidos").decimalValue())
                .isEqualByComparingTo("18.26");
        assertThat(prestacao.corpo().at("/arrecadacao/arrecadado").decimalValue())
                .isEqualByComparingTo("20478.38");

        // T18: January is closed on 01/02 and the 302's boleto carries the R$ 150,00 fee, due on 05/02/2027.
        assertThat(api(POST, "/api/v1/condominios/ipe/competencias/2027-01/despesas", SINDICO,
                Map.of("categoria", "PORTARIA", "descricao", "Portaria 24 horas", "valor", 8900.00)).status())
                .isEqualTo(201);
        relogio.irPara("2027-02-01T06:00");
        assertThat(api(POST, "/api/v1/condominios/ipe/competencias/2027-01/fechamento", SINDICO).status())
                .isEqualTo(201);
        assertThat(api(POST, "/api/v1/condominios/ipe/competencias/2027-01/cobrancas", SINDICO).status())
                .isEqualTo(201);
        JsonNode janeiro302 = cobrancaDa(unidade("302"), "2027-01", morador("302"));
        assertThat(janeiro302.get("vencimento").asText()).isEqualTo("2027-02-05");
        assertThat(janeiro302.get("adicionais")).singleElement().satisfies(item -> {
            assertThat(item.get("descricao").asText()).isEqualTo("Reserva: Salão de festas em 16/01/2027");
            assertThat(item.get("valor").decimalValue()).isEqualByComparingTo("150.00");
        });
    }

    @Test
    void t06DespesaEmCompetenciaFechada() throws Exception {
        api(POST, DEZEMBRO + "/fechamento", SINDICO);

        Resposta despesa = api(POST, DEZEMBRO + "/despesas", SINDICO,
                Map.of("categoria", "LIMPEZA", "valor", 120.00));

        assertThat(despesa.status()).isEqualTo(409);
        assertThat(despesa.corpo().get("title").asText()).isEqualTo("competencia-fechada");
    }

    @Test
    void cadastroDeOutroCondominioPelaAdministradora() throws Exception {
        List<Map<String, String>> unidades = new ArrayList<>();
        for (int i = 1; i <= 10; i++) unidades.add(Map.of("identificacao", "Casa " + i, "fracao", "1/10"));

        Resposta cadastro = api(POST, "/api/v1/condominios/jatoba/unidades", ADMINISTRADORA,
                Map.of("nome", "Residencial Jatobá", "cidade", "Contagem", "unidades", unidades));
        Resposta fechamento = api(POST, "/api/v1/condominios/jatoba/competencias/2026-12/fechamento",
                ADMINISTRADORA);

        assertThat(cadastro.status()).isEqualTo(201);
        assertThat(cadastro.corpo().get("quantidade").asInt()).isEqualTo(10);
        assertThat(fechamento.status()).isEqualTo(201);
        assertThat(fechamento.corpo().get("totalRateado").decimalValue()).isEqualByComparingTo("0.00");
    }

    @Test
    void fechamentoEEmissaoPeloAgendador(@org.springframework.beans.factory.annotation.Autowired
                                         br.pucminas.bloco.adaptadores.entrada.agendador.FechamentoAgendado fechamento,
                                         @org.springframework.beans.factory.annotation.Autowired
                                         br.pucminas.bloco.adaptadores.entrada.agendador.EmissaoAgendada emissao)
            throws Exception {
        fechamento.rodarNoDia1();
        emissao.rodarNoDia1();

        assertThat(api(GET, "/api/v1/unidades/" + unidade("504") + "/cobrancas", SINDICO).corpo().get("cobrancas"))
                .singleElement().satisfies(c -> assertThat(c.get("total").decimalValue())
                        .isEqualByComparingTo("730.72"));
    }

    private JsonNode cobrancaDeDezembro(String identificacao) throws Exception {
        return cobrancaDa(unidade(identificacao), "2026-12", SINDICO);
    }

    private JsonNode cobrancaDa(String unidadeId, String competencia, String token) throws Exception {
        for (JsonNode c : api(GET, "/api/v1/unidades/" + unidadeId + "/cobrancas", token).corpo().get("cobrancas")) {
            if (c.get("competencia").asText().equals(competencia)) return c;
        }
        throw new AssertionError("sem cobrança de " + competencia);
    }

    private List<String> identificacoes() throws Exception {
        List<String> lista = new ArrayList<>();
        api(GET, "/api/v1/condominios/ipe/unidades", SINDICO).corpo().get("unidades")
                .forEach(u -> lista.add(u.get("identificacao").asText()));
        return lista;
    }

    private static String cota(JsonNode fechamento, String unidade) {
        for (JsonNode c : fechamento.get("cotas")) {
            if (c.get("unidade").asText().equals(unidade)) return c.get("valor").decimalValue().toPlainString();
        }
        throw new AssertionError("sem cota de " + unidade);
    }

    private static long centavos(JsonNode valor) {
        return valor.decimalValue().movePointRight(2).longValueExact();
    }
}
