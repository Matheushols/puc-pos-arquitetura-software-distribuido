package br.pucminas.garagem.interacoes;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

import br.pucminas.garagem.plataforma.teste.Pedidos;

class PropostasIT extends TesteDeInteracoes {

    /** T07, T08 and T09, with the price of section 18.5. */
    @Test
    void minimoDeSetentaPorCentoEUmaPorVez() {
        String anuncio = anunciar("66900.00");
        HttpGraphQlTester larissa = comprador(UUID.randomUUID());

        GraphQlTester.Response baixa = enviar(larissa, anuncio, "45000.00");
        baixa.path("enviarProposta.erros[0].codigo").entity(String.class).isEqualTo("PROPOSTA_ABAIXO_DO_MINIMO");
        baixa.path("enviarProposta.erros[0].campo").entityList(String.class).containsExactly("input", "valor");
        enviar(larissa, anuncio, "46829.99").path("enviarProposta.erros[0].codigo").entity(String.class)
                .isEqualTo("PROPOSTA_ABAIXO_DO_MINIMO");

        GraphQlTester.Response exata = enviar(larissa, anuncio, "46830.00");
        exata.path("enviarProposta.erros").entityList(Object.class).hasSize(0);
        exata.path("enviarProposta.proposta.status").entity(String.class).isEqualTo("ABERTA");

        enviar(larissa, anuncio, "50000.00").path("enviarProposta.erros[0].codigo").entity(String.class)
                .isEqualTo("PROPOSTA_JA_ABERTA");
    }

    /** Section 18.5: 64,000, counteroffer of 65,500, accepted. */
    @Test
    void contrapropostaAceitaPelaCompradora() {
        String anuncio = anunciar("66900.00");
        HttpGraphQlTester larissa = comprador(UUID.randomUUID());
        HttpGraphQlTester loja = dono(LOJA);
        String proposta = enviar(larissa, anuncio, "64000.00").path("enviarProposta.proposta.id")
                .entity(String.class).get();

        codigo(responder(larissa, proposta, "ACEITAR", null)).isEqualTo("NAO_E_DONO");
        codigo(responder(loja, proposta, "CONTRAPROPOR", "63000.00")).isEqualTo("VALOR_INVALIDO");
        GraphQlTester.Response contraproposta = responder(loja, proposta, "CONTRAPROPOR", "65500.00");
        contraproposta.path("responderProposta.proposta.status").entity(String.class).isEqualTo("CONTRAPROPOSTA");
        contraproposta.path("responderProposta.proposta.valorContraproposta").entity(String.class)
                .isEqualTo("65500.00");
        codigo(responder(loja, proposta, "ACEITAR", null)).isEqualTo("NAO_E_DONO");
        codigo(enviar(larissa, anuncio, "65000.00"), "enviarProposta").isEqualTo("PROPOSTA_JA_ABERTA");
        responder(larissa, proposta, "ACEITAR", null).path("responderProposta.proposta.status").entity(String.class)
                .isEqualTo("ACEITA");
        codigo(responder(loja, proposta, "RECUSAR", null)).isEqualTo("PROPOSTA_ENCERRADA");
    }

    @Test
    void terceiroNaoSabeQueAPropostaExiste() {
        String proposta = enviar(comprador(UUID.randomUUID()), anunciar("66900.00"), "64000.00")
                .path("enviarProposta.proposta.id").entity(String.class).get();
        codigo(responder(comprador(UUID.randomUUID()), proposta, "ACEITAR", null)).isEqualTo("NAO_ENCONTRADO");
        codigo(responder(dono(UUID.randomUUID()), proposta, "ACEITAR", null)).isEqualTo("NAO_ENCONTRADO");
    }

    @Test
    void expiraEm48HorasELiberaUmaNova() {
        String anuncio = anunciar("66900.00");
        HttpGraphQlTester larissa = comprador(UUID.randomUUID());
        String proposta = enviar(larissa, anuncio, "64000.00").path("enviarProposta.proposta.id")
                .entity(String.class).get();
        relogio.adiantar(Duration.ofHours(48).plusMinutes(1));

        codigo(responder(dono(LOJA), proposta, "ACEITAR", null)).isEqualTo("PROPOSTA_ENCERRADA");
        enviar(larissa, anuncio, "64000.00").path("enviarProposta.erros").entityList(Object.class).hasSize(0);
        larissa.document("{ minhasPropostas { totalCount edges { node { status } } } }").execute()
                .path("minhasPropostas.edges[*].node.status").entityList(String.class)
                .containsExactly("ABERTA", "EXPIRADA");
    }

    @Test
    void anuncioVendidoCancelaAsPropostas() {
        String anuncio = anunciar("66900.00");
        HttpGraphQlTester larissa = comprador(UUID.randomUUID());
        enviar(larissa, anuncio, "64000.00");
        mudarStatus(anuncio, "66900.00", "VENDIDO");
        larissa.document("{ minhasPropostas { edges { node { status } } } }").execute()
                .path("minhasPropostas.edges[0].node.status").entity(String.class).isEqualTo("CANCELADA");
        codigo(enviar(larissa, anuncio, "64000.00"), "enviarProposta").isEqualTo("ANUNCIO_INDISPONIVEL");
    }

    /** T12: each ad is checked on its own, and the buyer who made the proposal does not see the list either. */
    @Test
    void propostasSoParaODono() {
        String anuncio = anunciar("66900.00");
        enviar(comprador(UUID.randomUUID()), anuncio, "64000.00");
        List<Map<String, Object>> representacao = List.of(Pedidos.representacao("Anuncio", anuncio));
        String campos = "totalFavoritos propostas { valor } totalPropostas";

        Pedidos.entidades(dono(UUID.randomUUID()), "Anuncio", campos, representacao).errors()
                .satisfy(erros -> assertThat(erros).hasSize(2).allSatisfy(erro ->
                        assertThat(erro.getExtensions()).containsEntry("code", "FORBIDDEN")))
                .path("_entities[0].propostas").valueIsNull()
                .path("_entities[0].totalFavoritos").entity(Integer.class).isEqualTo(0);

        GraphQlTester.Response doDono = Pedidos.entidades(dono(LOJA), "Anuncio", campos, representacao);
        doDono.path("_entities[0].propostas[0].valor").entity(String.class).isEqualTo("64000.00");
        doDono.path("_entities[0].totalPropostas").entity(Integer.class).isEqualTo(1);
    }

    @Test
    void donoNaoFazPropostaNoProprioAnuncio() {
        codigo(enviar(dono(LOJA), anunciar("66900.00"), "64000.00"), "enviarProposta")
                .isEqualTo("ANUNCIO_INDISPONIVEL");
    }

    private static GraphQlTester.Response enviar(HttpGraphQlTester quem, String anuncio, String valor) {
        return quem.document("""
                mutation($input: EnviarPropostaInput!) { enviarProposta(input: $input) {
                    proposta { id status expiraEm } erros { codigo campo } } }""")
                .variable("input", Map.of("anuncioId", anuncio, "valor", valor)).execute();
    }

    private static GraphQlTester.Response responder(HttpGraphQlTester quem, String proposta, String acao,
            String valor) {
        Map<String, Object> input = new HashMap<>(Map.of("propostaId", proposta, "acao", acao));
        input.put("valor", valor);
        return quem.document("""
                mutation($input: ResponderPropostaInput!) { responderProposta(input: $input) {
                    proposta { status valorContraproposta } erros { codigo } } }""")
                .variable("input", input).execute();
    }

    private static GraphQlTester.Entity<String, ?> codigo(GraphQlTester.Response resposta) {
        return codigo(resposta, "responderProposta");
    }

    private static GraphQlTester.Entity<String, ?> codigo(GraphQlTester.Response resposta, String mutacao) {
        return resposta.path(mutacao + ".erros[0].codigo").entity(String.class);
    }
}
