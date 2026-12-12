package br.pucminas.navalha.web;

import br.pucminas.navalha.AssinaturaHmac;
import br.pucminas.navalha.TesteDeIntegracao;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The web layer over the whole application: PRG, CSRF, escaping, access, HTMX fragments and the PIX webhook. */
@AutoConfigureMockMvc
class WebIT extends TesteDeIntegracao {

    private static final String SENHA = "senha-de-teste";
    private static final String SEGREDO = "segredo-de-teste";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    // ---------------------------------------------------------------- public page

    @Test
    @DisplayName("T23: a requisição HTMX de horários devolve só o fragmento, sem <html>")
    void t23FragmentoHtmx() throws Exception {
        String corpo = mvc.perform(get("/s/esquina/horarios")
                        .param("servico", "3").param("prof", "qualquer").param("dia", "2026-12-19")
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(corpo).doesNotContain("<html").doesNotContain("<head");
        Document fragmento = Jsoup.parseBodyFragment(corpo);
        assertThat(fragmento.select("#horarios .horario strong").eachText()).containsExactly("12:10", "13:00", "13:10");
        assertThat(fragmento.select("#horarios .horario span").eachText()).containsExactly("Marcos", "Thiago", "Thiago");
    }

    @Test
    @DisplayName("Sem HTMX, a mesma URL devolve 303 para a página inteira")
    void horariosSemHtmxRedirecionam() throws Exception {
        mvc.perform(get("/s/esquina/horarios").param("servico", "3").param("prof", "qualquer").param("dia", "2026-12-19"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrlPattern("/s/esquina?*dia=2026-12-19*"));
    }

    @Test
    @DisplayName("A página pública inteira traz o layout, os horários e a política de segurança de conteúdo")
    void paginaPublica() throws Exception {
        MvcResult resultado = mvc.perform(get("/s/esquina")
                        .param("servico", "3").param("prof", "3").param("dia", "2026-12-19"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("script-src 'self'")))
                .andReturn();

        Document pagina = Jsoup.parse(resultado.getResponse().getContentAsString());
        assertThat(pagina.select("h1").text()).isEqualTo("Barbearia Esquina");
        assertThat(pagina.select("#horarios .horario strong").eachText()).containsExactly("12:10");
        assertThat(pagina.select("script:not([src])")).as("nenhum script inline (CSP)").isEmpty();
        assertThat(pagina.select("[style]")).as("nenhum estilo inline (CSP)").isEmpty();
    }

    @Test
    @DisplayName("Salão inexistente: 404 com a página de erro")
    void salaoInexistente() throws Exception {
        mvc.perform(get("/s/nao-existe")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("T19: o POST do agendamento responde 303; repetir o GET (F5) não cria outro agendamento")
    void t19PostRedirectGet() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        MvcResult resultado = mvc.perform(agendar(sessao, "Júnior", "junior@exemplo.com", "3", "qualquer", "2026-12-19T12:10:00"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrlPattern("/s/esquina/agendamentos/*/confirmado"))
                .andReturn();
        String confirmacao = resultado.getResponse().getRedirectedUrl();
        int antes = agendamentosCriadosNoTeste();

        for (int f5 = 0; f5 < 2; f5++) {
            String pagina = mvc.perform(get(confirmacao).session(sessao))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(Jsoup.parse(pagina).select("h1").text()).isEqualTo("Agendamento confirmado");
        }

        assertThat(antes).isEqualTo(1);
        assertThat(agendamentosCriadosNoTeste()).isEqualTo(1);
    }

    @Test
    @DisplayName("A confirmação só abre na sessão que criou o agendamento (LGPD)")
    void confirmacaoSoNaSessaoQueCriou() throws Exception {
        String confirmacao = mvc.perform(agendar(new MockHttpSession(), "Júnior", "junior@exemplo.com", "3", "3", "2026-12-19T12:10:00"))
                .andReturn().getResponse().getRedirectedUrl();

        mvc.perform(get(confirmacao).session(new MockHttpSession())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("16.3: o segundo cliente no mesmo horário recebe 409, a mensagem e a lista atualizada")
    void horarioOcupadoEntreAEscolhaEOClique() throws Exception {
        mvc.perform(agendar(new MockHttpSession(), "Júnior", "junior@exemplo.com", "3", "3", "2026-12-19T12:10:00"))
                .andExpect(status().isSeeOther());

        String pagina = mvc.perform(agendar(new MockHttpSession(), "Felipe", "felipe@exemplo.com", "3", "3", "2026-12-19T12:10:00"))
                .andExpect(status().isConflict())
                .andReturn().getResponse().getContentAsString();

        Document documento = Jsoup.parse(pagina);
        assertThat(documento.select(".alerta.erro").text()).isEqualTo("Este horário acabou de ser ocupado. Veja os horários disponíveis:");
        assertThat(documento.select("#horarios .horario strong").eachText()).containsExactly("13:00", "13:10");
    }

    @Test
    @DisplayName("Formulário inválido volta com 422 e a mensagem ao lado do campo")
    void formularioInvalido() throws Exception {
        String pagina = mvc.perform(agendar(new MockHttpSession(), "J", "nao-e-email", "3", "3", "2026-12-19T12:10:00"))
                .andExpect(status().isUnprocessableEntity())
                .andReturn().getResponse().getContentAsString();

        Document documento = Jsoup.parse(pagina);
        assertThat(documento.select("#nome-erro").text()).isEqualTo("O nome precisa ter de 2 a 80 caracteres.");
        assertThat(documento.select("#email-erro").text()).isEqualTo("Informe um e-mail válido.");
        assertThat(documento.select("#nome").attr("value")).isEqualTo("J");
        assertThat(agendamentosCriadosNoTeste()).isZero();
    }

    @Test
    @DisplayName("T20: POST sem token CSRF é recusado com 403")
    void t20SemCsrf() throws Exception {
        mvc.perform(post("/s/esquina/agendamentos")
                        .param("servico", "3").param("prof", "3").param("inicio", "2026-12-19T12:10:00")
                        .param("nome", "Júnior").param("email", "junior@exemplo.com").param("telefone", "31991000099"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/painel/agendamentos/1/falta").session(entrar("gerente@esquina.com.br")))
                .andExpect(status().isForbidden());

        assertThat(agendamentosCriadosNoTeste()).isZero();
    }

    // ---------------------------------------------------------------- panel

    @Test
    @DisplayName("T21: um nome com <script> aparece escapado na agenda")
    void t21NomeEscapadoNaAgenda() throws Exception {
        String ataque = "<script>alert('x')</script>";
        mvc.perform(agendar(new MockHttpSession(), ataque, "ataque@exemplo.com", "1", "1", "2026-12-19T14:00:00"))
                .andExpect(status().isSeeOther());

        String html = mvc.perform(get("/painel/agenda").param("dia", "2026-12-19").session(entrar("gerente@esquina.com.br")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;").doesNotContain(ataque);
        assertThat(Jsoup.parse(html).select(".cartao .cliente").eachText()).contains(ataque);
    }

    @Test
    @DisplayName("T22: o profissional de um salão não age sobre o agendamento de outro salão (403)")
    void t22OutroSalao() throws Exception {
        long agendamentoDoOutroSalao = criarOutroSalaoComAgendamento();
        MockHttpSession rafael = entrar("rafael@esquina.com.br");

        mvc.perform(post("/painel/agendamentos/{id}/concluir", agendamentoDoOutroSalao).session(rafael).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/painel/agendamentos/{id}/falta", agendamentoDoOutroSalao).session(rafael).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT status FROM agendamento WHERE id = ?", String.class, agendamentoDoOutroSalao))
                .isEqualTo("CONFIRMADO");
    }

    @Test
    @DisplayName("O profissional vê só a própria coluna e não abre telas de gerente")
    void profissionalVeSoASuaAgenda() throws Exception {
        MockHttpSession marcos = entrar("marcos@esquina.com.br");

        String html = mvc.perform(get("/painel/agenda").param("dia", "2026-12-19").session(marcos))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(Jsoup.parse(html).select("thead th").eachText()).containsExactly("Hora", "Marcos");

        mvc.perform(get("/painel/comissoes").session(marcos)).andExpect(status().isForbidden());
        mvc.perform(get("/painel/servicos").session(marcos)).andExpect(status().isForbidden());
        mvc.perform(post("/painel/agendamentos/{id}/falta", agendamentoDoSeed("Rafael", "09:00")).session(marcos).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Painel sem login redireciona para a tela de login; senha errada volta com erro")
    void login() throws Exception {
        mvc.perform(get("/painel/agenda")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/painel/login"));

        mvc.perform(post("/painel/login").with(csrf()).param("email", "gerente@esquina.com.br").param("senha", "errada"))
                .andExpect(redirectedUrl("/painel/login?erro"));
    }

    @Test
    @DisplayName("16.5: marcar falta por HTMX devolve só o cartão, que fica cinza")
    void faltaPorHtmx() throws Exception {
        long id = agendamentoDoSeed("Rafael", "09:00");
        MockHttpSession gerente = entrar("gerente@esquina.com.br");
        relogio.ajustar("2026-12-19T09:20:00-03:00");

        String corpo = mvc.perform(post("/painel/agendamentos/{id}/falta", id).session(gerente).with(csrf())
                        .param("dia", "2026-12-19").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(corpo).doesNotContain("<html");
        Document cartao = Jsoup.parseBodyFragment(corpo);
        assertThat(cartao.select("#ag-" + id).hasClass("status-falta")).isTrue();
        assertThat(cartao.select("#ag-" + id + " .status").text()).isEqualTo("Falta");
        assertThat(cartao.select("#ag-" + id + " button")).isEmpty();
    }

    @Test
    @DisplayName("Falta cedo demais por HTMX: 422 e a mensagem vai para a área de avisos")
    void faltaCedoDemaisPorHtmx() throws Exception {
        long id = agendamentoDoSeed("Rafael", "09:00");
        relogio.ajustar("2026-12-19T09:14:00-03:00");

        String corpo = mvc.perform(post("/painel/agendamentos/{id}/falta", id).session(entrar("gerente@esquina.com.br"))
                        .with(csrf()).header("HX-Request", "true"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(header().string("HX-Retarget", "#avisos"))
                .andReturn().getResponse().getContentAsString();

        assertThat(Jsoup.parseBodyFragment(corpo).select(".alerta").text())
                .isEqualTo("A falta só pode ser marcada 15 minutos depois do início.");
    }

    @Test
    @DisplayName("Sem JavaScript, marcar concluído responde 303 de volta para a agenda do dia")
    void concluirSemHtmx() throws Exception {
        long id = agendamentoDoSeed("Rafael", "09:00");
        relogio.ajustar("2026-12-19T09:40:00-03:00");

        mvc.perform(post("/painel/agendamentos/{id}/concluir", id).session(entrar("gerente@esquina.com.br")).with(csrf())
                        .param("dia", "2026-12-19"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/painel/agenda?dia=2026-12-19"));
    }

    @Test
    @DisplayName("T17 na tela: comissões de dezembro")
    void comissoesNaTela() throws Exception {
        String html = mvc.perform(get("/painel/comissoes").param("mes", "2026-12").session(entrar("gerente@esquina.com.br")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(Jsoup.parse(html).select("tbody td strong").eachText())
                .containsExactly("R$ 3.677,50", "R$ 2.295,00", "R$ 2.887,00");
        assertThat(Jsoup.parse(html).select("tfoot strong").text()).isEqualTo("R$ 8.859,50");
    }

    // ---------------------------------------------------------------- PIX webhook

    @Test
    @DisplayName("Webhook com assinatura válida confirma o sinal; sem assinatura válida responde 401")
    void webhookDoPix() throws Exception {
        MockHttpSession caio = new MockHttpSession();
        mvc.perform(agendar(caio, "Caio", "caio@exemplo.com", "1", "1", "2026-12-19T14:00:00"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrlPattern("/s/esquina/agendamentos/*/sinal"));
        String idPix = jdbc.queryForObject("SELECT id_pix FROM pagamento_sinal WHERE id_pix <> 'pix-exemplo-0001'", String.class);
        String corpo = "{\"idPix\":\"" + idPix + "\",\"valor\":15.00,\"status\":\"PAGO\"}";

        mvc.perform(post("/webhooks/pix").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Assinatura", AssinaturaHmac.assinar("outro-segredo", corpo)))
                .andExpect(status().isUnauthorized());
        assertThat(statusDoSinal(idPix)).isEqualTo("AGUARDANDO_SINAL");

        mvc.perform(post("/webhooks/pix").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header("X-Assinatura", AssinaturaHmac.assinar(SEGREDO, corpo)))
                .andExpect(status().isOk());
        assertThat(statusDoSinal(idPix)).isEqualTo("CONFIRMADO");
    }

    // ---------------------------------------------------------------- helpers

    private org.springframework.test.web.servlet.RequestBuilder agendar(MockHttpSession sessao, String nome, String email,
                                                                        String servico, String prof, String inicio) {
        return post("/s/esquina/agendamentos").session(sessao).with(csrf())
                .param("servico", servico).param("prof", prof).param("inicio", inicio)
                .param("nome", nome).param("email", email).param("telefone", "(31) 99100-0099");
    }

    private MockHttpSession entrar(String email) throws Exception {
        MvcResult resultado = mvc.perform(post("/painel/login").with(csrf()).param("email", email).param("senha", SENHA))
                .andExpect(redirectedUrl("/painel/agenda"))
                .andReturn();
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private int agendamentosCriadosNoTeste() {
        return jdbc.queryForObject("SELECT count(*) FROM agendamento WHERE criado_em >= TIMESTAMPTZ '2026-12-18 00:00-03'",
                Integer.class);
    }

    private long agendamentoDoSeed(String profissional, String hora) {
        return jdbc.queryForObject("""
                SELECT a.id FROM agendamento a JOIN profissional p ON p.id = a.profissional_id
                 WHERE p.nome = ? AND a.inicio = (TIMESTAMP '2026-12-19 00:00' + CAST(? AS TIME)) AT TIME ZONE 'America/Sao_Paulo'
                """, Long.class, profissional, hora);
    }

    private String statusDoSinal(String idPix) {
        return jdbc.queryForObject("""
                SELECT a.status FROM agendamento a JOIN pagamento_sinal p ON p.agendamento_id = a.id WHERE p.id_pix = ?
                """, String.class, idPix);
    }

    private long criarOutroSalaoComAgendamento() {
        long salao = jdbc.queryForObject("""
                INSERT INTO salao (slug, nome, fuso) VALUES ('outro', 'Outro Salão', 'America/Sao_Paulo') RETURNING id
                """, Long.class);
        long servico = jdbc.queryForObject("""
                INSERT INTO servico (salao_id, nome, duracao_min, preco) VALUES (?, 'Corte', 30, 40.00) RETURNING id
                """, Long.class, salao);
        long profissional = jdbc.queryForObject("""
                INSERT INTO profissional (salao_id, nome, percentual_comissao) VALUES (?, 'Beto', 50) RETURNING id
                """, Long.class, salao);
        long cliente = jdbc.queryForObject("""
                INSERT INTO cliente (salao_id, nome, email, telefone) VALUES (?, 'Zé', 'ze@exemplo.com', '31991000077') RETURNING id
                """, Long.class, salao);
        return jdbc.queryForObject("""
                INSERT INTO agendamento (profissional_id, servico_id, cliente_id, inicio, fim, preco, status, token_cancelamento, criado_em)
                VALUES (?, ?, ?, TIMESTAMPTZ '2026-12-19 10:00-03', TIMESTAMPTZ '2026-12-19 10:30-03', 40.00, 'CONFIRMADO',
                        'tokenoutrosalao0000000000000001', TIMESTAMPTZ '2026-12-19 08:00-03')
                RETURNING id
                """, Long.class, profissional, servico, cliente);
    }
}
