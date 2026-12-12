package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.Mailpit;
import br.pucminas.navalha.TesteDeIntegracao;
import br.pucminas.navalha.modelo.dados.AgendaDoDia;
import br.pucminas.navalha.modelo.dados.AgendamentoCriado;
import br.pucminas.navalha.modelo.dados.CelulaAgenda;
import br.pucminas.navalha.modelo.dados.ColunaAgenda;
import br.pucminas.navalha.modelo.dados.DadosCliente;
import br.pucminas.navalha.modelo.dados.DadosServico;
import br.pucminas.navalha.modelo.dados.HorarioLivre;
import br.pucminas.navalha.modelo.dados.HorariosDoDia;
import br.pucminas.navalha.modelo.dados.LinhaAgenda;
import br.pucminas.navalha.modelo.dados.Operador;
import br.pucminas.navalha.modelo.dados.PedidoAgendamento;
import br.pucminas.navalha.modelo.dados.PedidoEncaixe;
import br.pucminas.navalha.modelo.dados.ResultadoPagamento;
import br.pucminas.navalha.modelo.dados.ResumoAgendamento;
import br.pucminas.navalha.modelo.dados.ResumoCancelamento;
import br.pucminas.navalha.modelo.dados.TipoCelula;
import br.pucminas.navalha.modelo.entidades.Perfil;
import br.pucminas.navalha.modelo.entidades.ResultadoCancelamento;
import br.pucminas.navalha.modelo.entidades.StatusAgendamento;
import br.pucminas.navalha.modelo.excecoes.AcessoNegadoException;
import br.pucminas.navalha.modelo.excecoes.AntecedenciaInsuficienteException;
import br.pucminas.navalha.modelo.excecoes.ForaDaJanelaException;
import br.pucminas.navalha.modelo.excecoes.HorarioOcupadoException;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class ServicoAgendaIT extends TesteDeIntegracao {

    private static final LocalDate SABADO = LocalDate.of(2026, 12, 19);
    private static final LocalDate TERCA = LocalDate.of(2026, 12, 22);
    private static final long CORTE = 1;
    private static final long CORTE_E_BARBA = 3;
    private static final long RAFAEL = 1;
    private static final long THIAGO = 2;
    private static final long MARCOS = 3;
    private static final Operador GERENTE = new Operador(1, null, Perfil.GERENTE);

    @Autowired
    private ServicoAgenda agenda;
    @Autowired
    private ServicoCadastro cadastro;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Mailpit mailpit;

    @Test
    @DisplayName("Seção 16.2: corte + barba com qualquer profissional às 08:00 de sábado")
    void horariosDoExemplo() {
        HorariosDoDia horarios = agenda.horariosDoDia("esquina", CORTE_E_BARBA, null, SABADO);

        assertThat(horarios.horarios()).containsExactly(
                new HorarioLivre(LocalTime.of(12, 10), List.of("Marcos")),
                new HorarioLivre(LocalTime.of(13, 0), List.of("Thiago")),
                new HorarioLivre(LocalTime.of(13, 10), List.of("Thiago")));
    }

    @Test
    @DisplayName("Seção 16.3: Júnior fica com 12:10, Felipe recebe 'horário ocupado' e a lista atualizada")
    void juniorEFelipe() {
        AgendamentoCriado junior = agenda.agendar(pedido(CORTE_E_BARBA, null, "12:10", "Júnior", "junior@exemplo.com"));

        assertThat(junior.exigeSinal()).isFalse();
        assertThat(agenda.resumoDoAgendamento("esquina", junior.id()).profissional()).isEqualTo("Marcos");
        assertThatThrownBy(() -> agenda.agendar(pedido(CORTE_E_BARBA, MARCOS, "12:10", "Felipe", "felipe@exemplo.com")))
                .isInstanceOf(HorarioOcupadoException.class)
                .hasMessage("Este horário acabou de ser ocupado. Veja os horários disponíveis:");
        assertThat(agenda.horariosDoDia("esquina", CORTE_E_BARBA, null, SABADO).horarios())
                .extracting(HorarioLivre::hora)
                .containsExactly(LocalTime.of(13, 0), LocalTime.of(13, 10));
    }

    @Test
    @DisplayName("T07: um dia a 31 dias é recusado, na lista e no agendamento")
    void foraDaJanela() {
        LocalDate trintaEUmDias = SABADO.plusDays(31);

        HorariosDoDia horarios = agenda.horariosDoDia("esquina", CORTE, null, trintaEUmDias);

        assertThat(horarios.horarios()).isEmpty();
        assertThat(horarios.aviso()).contains("30 dias");
        assertThatThrownBy(() -> agenda.agendar(new PedidoAgendamento("esquina", CORTE, null,
                trintaEUmDias.atTime(10, 0), cliente("Ana", "ana@exemplo.com"))))
                .isInstanceOf(ForaDaJanelaException.class);
        assertThat(agenda.horariosDoDia("esquina", CORTE, null, SABADO.plusDays(30)).aviso()).isNull();
    }

    @Test
    @DisplayName("T08: dois agendamentos simultâneos no mesmo horário, um aceito e um recusado")
    void agendamentosSimultaneos() throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        Callable<Boolean> tentativa = () -> {
            largada.await();
            try {
                agenda.agendar(pedido(CORTE_E_BARBA, MARCOS, "12:10", "Cliente", "c" + System.nanoTime() + "@exemplo.com"));
                return true;
            } catch (HorarioOcupadoException e) {
                return false;
            }
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> primeiro = executor.submit(tentativa);
            Future<Boolean> segundo = executor.submit(tentativa);
            largada.countDown();

            List<Boolean> resultados = List.of(primeiro.get(), segundo.get());

            assertThat(resultados).containsExactlyInAnyOrder(true, false);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("T10: qualquer profissional com empate de atendimentos vai para a ordem alfabética")
    void empateEmOrdemAlfabetica() {
        relogio.ajustar("2026-12-22T08:00:00-03:00");
        List<String> atribuidos = new ArrayList<>();
        for (String nome : List.of("Ana", "Bia", "Caio")) {
            AgendamentoCriado criado = agenda.agendar(new PedidoAgendamento("esquina", CORTE, null,
                    TERCA.atTime(10, 0), cliente(nome, nome.toLowerCase() + "-t10@exemplo.com")));
            atribuidos.add(agenda.resumoDoAgendamento("esquina", criado.id()).profissional());
        }

        assertThat(atribuidos).containsExactly("Marcos", "Rafael", "Thiago");
    }

    @Test
    @DisplayName("RN05: com qualquer profissional, vai para quem tem menos atendimentos marcados no dia")
    void menosAtendimentosNoDia() {
        relogio.ajustar("2026-12-22T08:00:00-03:00");
        agenda.agendar(new PedidoAgendamento("esquina", CORTE, MARCOS, TERCA.atTime(15, 0), cliente("Ana", "ana@exemplo.com")));
        agenda.agendar(new PedidoAgendamento("esquina", CORTE, RAFAEL, TERCA.atTime(15, 0), cliente("Bia", "bia@exemplo.com")));

        AgendamentoCriado criado = agenda.agendar(new PedidoAgendamento("esquina", CORTE, null, TERCA.atTime(11, 0),
                cliente("Caio", "caio-rn05@exemplo.com")));

        assertThat(agenda.resumoDoAgendamento("esquina", criado.id()).profissional()).isEqualTo("Thiago");
    }

    @Test
    @DisplayName("RN03: às 12:20, pedir 13:10 dá o aviso 'escolha um horário a partir de 13:20'")
    void antecedenciaMinima() {
        relogio.ajustar("2026-12-19T12:20:00-03:00");

        assertThatThrownBy(() -> agenda.agendar(pedido(CORTE, THIAGO, "13:10", "Ana", "ana@exemplo.com")))
                .isInstanceOf(AntecedenciaInsuficienteException.class)
                .hasMessage("Escolha um horário a partir de 13:20.");
    }

    @Test
    @DisplayName("T14 e seção 16.4: Caio tem 3 faltas, o agendamento aguarda o sinal e o PIX confirma")
    void caioPagaSinal() {
        relogio.ajustar("2026-12-19T09:30:00-03:00");

        AgendamentoCriado caio = agenda.agendar(pedido(CORTE, RAFAEL, "14:00", "Caio Ribeiro", "caio@exemplo.com"));

        ResumoAgendamento resumo = agenda.resumoDoAgendamento("esquina", caio.id());
        assertThat(caio.exigeSinal()).isTrue();
        assertThat(resumo.status()).isEqualTo(StatusAgendamento.AGUARDANDO_SINAL);
        assertThat(resumo.sinal()).isEqualByComparingTo("15.00");
        assertThat(resumo.prazoDoSinal()).isEqualTo(LocalDateTime.of(2026, 12, 19, 9, 45));
        assertThat(resumo.aPagarNoSalao()).isEqualByComparingTo("35.00");

        relogio.ajustar("2026-12-19T09:38:00-03:00");
        assertThat(agenda.confirmarSinal(resumo.idPix(), new BigDecimal("15.00"))).isEqualTo(ResultadoPagamento.CONFIRMADO);
        assertThat(agenda.confirmarSinal(resumo.idPix(), new BigDecimal("15.00"))).isEqualTo(ResultadoPagamento.JA_PAGO);
        assertThat(agenda.resumoDoAgendamento("esquina", caio.id()).status()).isEqualTo(StatusAgendamento.CONFIRMADO);
    }

    @Test
    @DisplayName("T14: o sinal de corte + barba para o Caio é R$ 22,50")
    void sinalDeCorteEBarba() {
        relogio.ajustar("2026-12-22T08:00:00-03:00");

        AgendamentoCriado caio = agenda.agendar(new PedidoAgendamento("esquina", CORTE_E_BARBA, RAFAEL,
                TERCA.atTime(9, 0), cliente("Caio Ribeiro", "CAIO@exemplo.com")));

        assertThat(agenda.resumoDoAgendamento("esquina", caio.id()).sinal()).isEqualByComparingTo("22.50");
    }

    @Test
    @DisplayName("T15: com a falta mais antiga do Caio há mais de 90 dias, não há sinal")
    void faltaAntigaNaoConta() {
        relogio.ajustar("2027-01-09T08:00:00-03:00"); // the 2026-10-10 no-show is now 91 days old

        AgendamentoCriado caio = agenda.agendar(new PedidoAgendamento("esquina", CORTE, RAFAEL,
                LocalDate.of(2027, 1, 9).atTime(10, 0), cliente("Caio Ribeiro", "caio@exemplo.com")));

        assertThat(caio.exigeSinal()).isFalse();
    }

    @Test
    @DisplayName("T16: sinal não pago em 15 minutos expira e o horário volta a ficar livre")
    void sinalExpira() {
        relogio.ajustar("2026-12-19T09:30:00-03:00");
        AgendamentoCriado caio = agenda.agendar(pedido(CORTE, RAFAEL, "14:00", "Caio Ribeiro", "caio@exemplo.com"));
        assertThat(horariosDeCorteDoRafael()).doesNotContain(LocalTime.of(14, 0));

        relogio.avancar(Duration.ofMinutes(14));
        assertThat(agenda.expirarSinaisVencidos()).isZero();
        relogio.avancar(Duration.ofMinutes(1));
        assertThat(agenda.expirarSinaisVencidos()).isEqualTo(1);

        assertThat(agenda.resumoDoAgendamento("esquina", caio.id()).status()).isEqualTo(StatusAgendamento.EXPIRADO);
        assertThat(horariosDeCorteDoRafael()).contains(LocalTime.of(14, 0));
    }

    @Test
    @DisplayName("T18: mudar o preço depois de agendar não muda o agendamento")
    void precoCongelado() {
        AgendamentoCriado criado = agenda.agendar(pedido(CORTE, THIAGO, "13:00", "Ana", "ana@exemplo.com"));

        cadastro.atualizarServico(GERENTE, CORTE, new DadosServico("Corte", 30, new BigDecimal("60.00"), true));

        assertThat(agenda.resumoDoAgendamento("esquina", criado.id()).preco()).isEqualByComparingTo("50.00");
    }

    @Test
    @DisplayName("T11 e T12 pelo link: cancelar cedo é grátis, e o link não serve duas vezes")
    void cancelamentoPeloLink() {
        AgendamentoCriado criado = agenda.agendar(pedido(CORTE, THIAGO, "13:00", "Ana", "ana@exemplo.com"));
        String token = token(criado.id());

        ResumoCancelamento antes = agenda.resumoCancelamento(token);
        assertThat(antes.cancelavel()).isTrue();
        assertThat(antes.semCusto()).isTrue();

        ResultadoCancelamento resultado = agenda.cancelar(token);

        assertThat(resultado.gratuito()).isTrue();
        assertThat(agenda.resumoCancelamento(token).cancelavel()).isFalse();
        assertThatThrownBy(() -> agenda.cancelar(token)).isInstanceOf(RegraNegocioException.class);
        assertThat(agenda.resumoCancelamento("x".repeat(32)).valido()).isFalse();
    }

    @Test
    @DisplayName("T12 pelo link: cancelar 1 h 59 min antes vira falta")
    void cancelamentoTardio() {
        AgendamentoCriado criado = agenda.agendar(pedido(CORTE, THIAGO, "13:00", "Ana", "ana@exemplo.com"));
        relogio.ajustar("2026-12-19T11:01:00-03:00");

        ResultadoCancelamento resultado = agenda.cancelar(token(criado.id()));

        assertThat(resultado.gratuito()).isFalse();
        assertThat(agenda.resumoDoAgendamento("esquina", criado.id()).status()).isEqualTo(StatusAgendamento.FALTA);
    }

    @Test
    @DisplayName("Seção 16.5: o Marcos marca a falta do Júnior às 12:25, e não antes")
    void faltaDoJunior() {
        AgendamentoCriado junior = agenda.agendar(pedido(CORTE_E_BARBA, MARCOS, "12:10", "Júnior", "junior@exemplo.com"));
        Operador marcos = new Operador(1, MARCOS, Perfil.PROFISSIONAL);

        relogio.ajustar("2026-12-19T12:24:00-03:00");
        assertThatThrownBy(() -> agenda.marcarFalta(marcos, junior.id())).isInstanceOf(RegraNegocioException.class);

        relogio.ajustar("2026-12-19T12:25:00-03:00");
        LinhaAgenda linha = agenda.marcarFalta(marcos, junior.id());

        assertThat(linha.status()).isEqualTo(StatusAgendamento.FALTA);
        assertThat(linha.podeMarcarFalta()).isFalse();
        assertThat(linha.cliente()).isEqualTo("Júnior");
    }

    @Test
    @DisplayName("T22: profissional de outro salão, ou de outra coluna, não mexe no agendamento")
    void acessoDeOutroSalao() {
        long deOutroSalao = criarOutroSalaoComProfissional();
        long agendamentoDoMarcos = jdbc.queryForObject("""
                SELECT id FROM agendamento WHERE profissional_id = 3 AND inicio = TIMESTAMPTZ '2026-12-19 10:00-03'""",
                Long.class);
        relogio.ajustar("2026-12-19T10:30:00-03:00");

        assertThatThrownBy(() -> agenda.marcarFalta(new Operador(2, deOutroSalao, Perfil.PROFISSIONAL), agendamentoDoMarcos))
                .isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> agenda.marcarFalta(new Operador(1, THIAGO, Perfil.PROFISSIONAL), agendamentoDoMarcos))
                .isInstanceOf(AcessoNegadoException.class);
        assertThat(agenda.agendaDoDia(new Operador(2, null, Perfil.GERENTE), SABADO).colunas())
                .extracting(ColunaAgenda::profissional).containsExactly("Lia");
    }

    @Test
    @DisplayName("RF10: o gerente vê as três colunas; o Marcos só a dele, com pausa e linhas de 10 minutos")
    void agendaDoDia() {
        AgendaDoDia doGerente = agenda.agendaDoDia(GERENTE, SABADO);
        AgendaDoDia doMarcos = agenda.agendaDoDia(new Operador(1, MARCOS, Perfil.PROFISSIONAL), SABADO);

        assertThat(doGerente.colunas()).extracting(ColunaAgenda::profissional).containsExactly("Marcos", "Rafael", "Thiago");
        assertThat(doGerente.horas()).first().isEqualTo(LocalTime.of(9, 0));
        assertThat(doGerente.horas()).last().isEqualTo(LocalTime.of(17, 50));
        assertThat(doMarcos.colunas()).extracting(ColunaAgenda::profissional).containsExactly("Marcos");

        assertThat(doMarcos.horas()).first().isEqualTo(LocalTime.of(10, 0));
        ColunaAgenda marcos = doGerente.colunas().getFirst();
        assertThat(celula(doGerente, marcos, "09:00").tipo()).isEqualTo(TipoCelula.FORA_DA_JORNADA);
        assertThat(celula(doGerente, marcos, "10:00").agendamentos()).extracting(LinhaAgenda::servico).containsExactly("Corte + barba");
        assertThat(celula(doGerente, marcos, "10:40").tipo()).isEqualTo(TipoCelula.OCUPADO);
        assertThat(celula(doGerente, marcos, "10:40").agendamentos()).isEmpty();
        assertThat(celula(doGerente, marcos, "12:10").tipo()).isEqualTo(TipoCelula.LIVRE);
        assertThat(celula(doGerente, marcos, "13:00").tipo()).isEqualTo(TipoCelula.PAUSA);
    }

    @Test
    @DisplayName("RF12: o gerente encaixa sem antecedência; o profissional não pode encaixar")
    void encaixe() {
        relogio.ajustar("2026-12-19T12:12:00-03:00");
        PedidoEncaixe pedido = new PedidoEncaixe(MARCOS, CORTE, SABADO.atTime(12, 10), cliente("Rui", "rui@exemplo.com"));

        assertThatThrownBy(() -> agenda.encaixar(new Operador(1, MARCOS, Perfil.PROFISSIONAL), pedido))
                .isInstanceOf(AcessoNegadoException.class);
        long id = agenda.encaixar(GERENTE, pedido);

        assertThat(agenda.resumoDoAgendamento("esquina", id).status()).isEqualTo(StatusAgendamento.CONFIRMADO);
    }

    @Test
    @DisplayName("RF14: confirmação no Mailpit com o link de cancelamento; lembretes das reservas da véspera")
    void emails() {
        mailpit.limpar();
        AgendamentoCriado criado = agenda.agendar(pedido(CORTE, THIAGO, "13:00", "Ana Souza", "ana@exemplo.com"));

        await().atMost(Duration.ofSeconds(10)).until(() -> !mailpit.mensagens().isEmpty());
        Mailpit.Mensagem confirmacao = mailpit.mensagens().getFirst();
        assertThat(confirmacao.para()).isEqualTo("ana@exemplo.com");
        assertThat(confirmacao.assunto()).isEqualTo("Agendamento confirmado - Barbearia Esquina");
        assertThat(mailpit.html(confirmacao.id())).contains("/cancelar/" + token(criado.id())).contains("13:00");

        List<Long> pendentes = agenda.lembretesPendentes();
        assertThat(pendentes).hasSize(20).doesNotContain(criado.id());
    }

    private List<LocalTime> horariosDeCorteDoRafael() {
        return agenda.horariosDoDia("esquina", CORTE, RAFAEL, SABADO).horarios().stream().map(HorarioLivre::hora).toList();
    }

    private static CelulaAgenda celula(AgendaDoDia agenda, ColunaAgenda coluna, String hora) {
        return coluna.celulas().get(agenda.horas().indexOf(LocalTime.parse(hora)));
    }

    private String token(long agendamentoId) {
        return jdbc.queryForObject("SELECT token_cancelamento FROM agendamento WHERE id = ?", String.class, agendamentoId);
    }

    private long criarOutroSalaoComProfissional() {
        jdbc.update("INSERT INTO salao (id, slug, nome, fuso) VALUES (2, 'aurora', 'Salão Aurora', 'America/Sao_Paulo')");
        return jdbc.queryForObject(
                "INSERT INTO profissional (salao_id, nome, percentual_comissao) VALUES (2, 'Lia', 40) RETURNING id",
                Long.class);
    }

    private static PedidoAgendamento pedido(long servico, Long profissional, String hora, String nome, String email) {
        return new PedidoAgendamento("esquina", servico, profissional, SABADO.atTime(LocalTime.parse(hora)),
                cliente(nome, email));
    }

    private static DadosCliente cliente(String nome, String email) {
        return new DadosCliente(nome, email, "(31) 99100-0099");
    }
}
