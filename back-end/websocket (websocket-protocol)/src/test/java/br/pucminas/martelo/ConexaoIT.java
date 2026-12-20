package br.pucminas.martelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.martelo.tempo_real.distribuicao.EntregaDeEventos;
import br.pucminas.martelo.tempo_real.sessoes.RegistroSessoes;
import br.pucminas.martelo.tempo_real.sessoes.SessaoCliente;
import br.pucminas.martelo.teste.ClienteCru;
import br.pucminas.martelo.teste.ClienteDeTeste;
import br.pucminas.martelo.teste.InstanciaDeTeste;
import br.pucminas.martelo.teste.Pregao;

/** Handshake, heartbeat, limits and roles (sections 10, 17 and 18), with shorter times. */
class ConexaoIT {

    private static InstanciaDeTeste instancia;

    @BeforeAll
    static void subir() {
        instancia = InstanciaDeTeste.subir("martelo-conexao", "martelo.tempo-real.ping=300ms",
                "martelo.tempo-real.sem-pong=2s", "martelo.tempo-real.verificacao=100ms",
                "martelo.tempo-real.presenca=200ms");
    }

    @AfterAll
    static void descer() {
        instancia.close();
    }

    @Test
    void boasVindasComAHoraDoServidor() {
        try (ClienteDeTeste cliente = conectar("comprador")) {
            JsonNode dados = cliente.proxima("BEM_VINDO").path("dados");
            assertThat(dados.path("horaServidor").asText()).matches("\\d{4}-\\d\\d-\\d\\dT.*Z");
            assertThat(dados.path("versaoProtocolo").asText()).isEqualTo("martelo.v1");
        }
    }

    @Test
    void presencaSomaOsConectados() {
        Pregao pregao = new Pregao(instancia).abrir();
        try (ClienteDeTeste um = conectar("comprador").entrar(pregao.leilao);
             ClienteDeTeste dois = conectar("comprador").entrar(pregao.leilao)) {
            dois.proxima("ESTADO_LOTE");
            await().atMost(Duration.ofSeconds(5))
                    .until(() -> um.proxima("PRESENCA").at("/dados/conectados").asInt() == 2);
        }
    }

    @Test
    void presencaNaoContaQuemJaSaiuDeOutraInstancia() {
        Pregao pregao = new Pregao(instancia).abrir();
        try (InstanciaDeTeste vizinha = InstanciaDeTeste.subir("martelo-vizinha", "martelo.tempo-real.presenca=200ms");
             ClienteDeTeste fica = pregao.conectar(instancia, UUID.randomUUID())) {
            ClienteDeTeste sai = pregao.conectar(vizinha, UUID.randomUUID());
            esperarConectados(fica, 2, Duration.ofSeconds(5));
            sai.close();
            esperarConectados(fica, 1, Duration.ofSeconds(5));

            pregao.conectar(vizinha, UUID.randomUUID());
            esperarConectados(fica, 2, Duration.ofSeconds(5));
            vizinha.close();
            esperarConectados(fica, 1, Duration.ofSeconds(5));
        }
    }

    private static void esperarConectados(ClienteDeTeste cliente, int quantos, Duration prazo) {
        await().atMost(prazo).until(() -> cliente.proxima("PRESENCA").at("/dados/conectados").asInt() == quantos);
    }

    @Test
    void t14_quemNaoRespondeAoPingEhFechado() throws Exception {
        double antes = instancia.fechadasCom(1001);
        try (ClienteDeTeste saudavel = conectar("comprador");
             ClienteCru mudo = new ClienteCru(instancia, tiquete(Duration.ofMinutes(5)))) {
            await().atMost(Duration.ofSeconds(10)).until(() -> instancia.fechadasCom(1001) == antes + 1);
            assertThat(saudavel.aberta()).isTrue();
        }
    }

    @Test
    void t15_clienteLentoEhFechadoSemAtrasarOsOutros() throws Exception {
        try (InstanciaDeTeste lenta = InstanciaDeTeste.subir("martelo-lenta", "martelo.tempo-real.envio=1s")) {
            Pregao pregao = new Pregao(lenta).abrir();
            try (ClienteDeTeste saudavel = pregao.conectar(lenta, pregao.comprador("Beatriz"));
                 ClienteCru lento = new ClienteCru(lenta, ClienteDeTeste.tiquete(lenta, UUID.randomUUID(),
                         "comprador", Duration.ofMinutes(5)))) {
                lento.enviar("{\"tipo\":\"ENTRAR\",\"leilao\":\"" + pregao.leilao + "\"}");
                RegistroSessoes registro = lenta.bean(RegistroSessoes.class);
                await().until(() -> registro.doLeilao(pregao.leilao).size() == 2);

                int enviadas = enviarAteAlguemCair(lenta, registro, pregao.leilao);

                assertThat(lenta.fechadasCom(4008)).isEqualTo(1);
                assertThat(saudavel.aberta()).isTrue();
                await().atMost(Duration.ofSeconds(2))
                        .until(() -> saudavel.recebidas("TESTE").size() == enviadas);
                assertThat(saudavel.atrasosMs()).hasSize(enviadas).allSatisfy(ms -> assertThat(ms).isLessThan(500));
            }
        }
    }

    private static int enviarAteAlguemCair(InstanciaDeTeste lenta, RegistroSessoes registro, String leilao)
            throws InterruptedException {
        String enchimento = "x".repeat(4000);
        int enviadas = 0;
        long limite = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (lenta.fechadasCom(4008) == 0 && System.nanoTime() < limite) {
            String mensagem = "{\"tipo\":\"TESTE\",\"em\":" + System.nanoTime() + ",\"x\":\"" + enchimento + "\"}";
            registro.doLeilao(leilao).forEach(sessao -> sessao.enviar(mensagem));
            enviadas++;
            Thread.sleep(1);
        }
        return enviadas;
    }

    @Test
    void t20_origemNaoPermitidaEhRecusadaSemGastarOTiquete() {
        String tiquete = tiquete(Duration.ofMinutes(5));

        assertThatThrownBy(() -> ClienteDeTeste.abrir(instancia, tiquete, "https://site-malicioso.exemplo",
                "martelo.v1")).hasStackTraceContaining("403");
        assertThatThrownBy(() -> ClienteDeTeste.abrir(instancia, tiquete, ClienteDeTeste.ORIGEM, "martelo.v9"))
                .hasStackTraceContaining("400");

        try (ClienteDeTeste cliente = ClienteDeTeste.comTiquete(instancia, tiquete)) {
            cliente.proxima("BEM_VINDO");
        }
    }

    @Test
    void t21_tiqueteSoValeUmaVez() {
        String tiquete = tiquete(Duration.ofMinutes(5));
        try (ClienteDeTeste primeiro = ClienteDeTeste.comTiquete(instancia, tiquete);
             ClienteDeTeste segundo = ClienteDeTeste.comTiquete(instancia, tiquete)) {
            primeiro.proxima("BEM_VINDO");
            assertThat(segundo.fechamento()).isEqualTo(4001);
            assertThat(primeiro.aberta()).isTrue();
        }
    }

    @Test
    void t22_seisMensagensEmUmSegundo() {
        try (ClienteDeTeste cliente = conectar("comprador")) {
            for (int i = 0; i < 6; i++) {
                cliente.comandar("SAIR_DEVAGAR", "le_9a1", 1);
            }
            assertThat(cliente.fechamento()).isEqualTo(4029);
            assertThat(cliente.recebidas("ERRO")).hasSizeLessThanOrEqualTo(5);
        }
    }

    @Test
    void t23_espectadorNaoDaLance() {
        Pregao pregao = new Pregao(instancia).abrir();
        try (ClienteDeTeste espectador = pregao.conectar(instancia, UUID.randomUUID())) {
            espectador.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "e-1");

            assertThat(codigo(espectador)).isEqualTo("NAO_HABILITADO");
            assertThat(pregao.lances("true")).isZero();
        }
    }

    @Test
    void soOLeiloeiroConduzOLote() {
        Pregao pregao = new Pregao(instancia);
        try (ClienteDeTeste comprador = conectar("comprador").entrar(pregao.leilao);
             ClienteDeTeste leiloeiro = conectar("leiloeiro").entrar(pregao.leilao)) {
            comprador.comandar("ABRIR_LOTE", pregao.leilao, Pregao.LOTE);
            assertThat(codigo(comprador)).isEqualTo("SEM_PERMISSAO");

            leiloeiro.comandar("ABRIR_LOTE", pregao.leilao, Pregao.LOTE);
            comprador.proxima("LOTE_ABERTO");
            leiloeiro.comandar("PAUSAR_LOTE", pregao.leilao, Pregao.LOTE);
            comprador.proxima("LOTE_PAUSADO");
            leiloeiro.comandar("RETOMAR_LOTE", pregao.leilao, Pregao.LOTE);
            comprador.proxima("LOTE_RETOMADO");
            leiloeiro.comandar("ENCERRAR_LOTE", pregao.leilao, Pregao.LOTE);
            assertThat(comprador.proxima("LOTE_ENCERRADO").path("seq").asLong()).isEqualTo(4);
        }
    }

    @Test
    void comandoSemEntrarNoLeilao() {
        Pregao pregao = new Pregao(instancia).abrir();
        try (ClienteDeTeste cliente = conectar("comprador")) {
            cliente.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "x-1");
            assertThat(codigo(cliente)).isEqualTo("FORA_DO_LEILAO");
            cliente.entrar("le_naoexiste");
            assertThat(codigo(cliente)).isEqualTo("LEILAO_NAO_ENCONTRADO");
            cliente.enviarTexto("isto não é JSON");
            assertThat(codigo(cliente)).isEqualTo("MENSAGEM_INVALIDA");
        }
    }

    @Test
    void mensagemGrandeDemais() {
        try (ClienteDeTeste cliente = conectar("comprador")) {
            cliente.enviarTexto("x".repeat(5000));
            assertThat(cliente.fechamento()).isEqualTo(1009);
        }
    }

    @Test
    void loginQueVenceComAConexaoAberta() {
        try (ClienteDeTeste cliente = ClienteDeTeste.comTiquete(instancia, tiquete(Duration.ofSeconds(1)))) {
            cliente.proxima("BEM_VINDO");
            assertThat(cliente.fechamento()).isEqualTo(4003);
        }
    }

    @Test
    void sairDoLeilaoEncerraNormalmente() {
        Pregao pregao = new Pregao(instancia).abrir();
        try (ClienteDeTeste cliente = pregao.conectar(instancia, UUID.randomUUID())) {
            cliente.enviar(java.util.Map.of("tipo", "SAIR", "leilao", pregao.leilao));
            assertThat(cliente.fechamento()).isEqualTo(1000);
        }
    }

    @Test
    void entradaProcessadaDepoisDaQuedaNaoDeixaConexaoFantasma() {
        Pregao pregao = new Pregao(instancia).abrir();
        RegistroSessoes registro = instancia.bean(RegistroSessoes.class);
        UUID usuario = UUID.randomUUID();
        SessaoCliente sessao;
        try (ClienteDeTeste cliente = pregao.conectar(instancia, usuario)) {
            sessao = registro.doLeilao(pregao.leilao).iterator().next();
            assertThat(sessao.usuarioId()).isEqualTo(usuario);
        }
        await().until(() -> registro.porId(sessao.id()).isEmpty() && registro.doLeilao(pregao.leilao).isEmpty());

        instancia.bean(EntregaDeEventos.class).entrar(sessao, pregao.leilao);

        assertThat(registro.doLeilao(pregao.leilao)).isEmpty();
    }

    private static String codigo(ClienteDeTeste cliente) {
        return cliente.proxima("ERRO").at("/dados/codigo").asText();
    }

    private static ClienteDeTeste conectar(String papel) {
        return ClienteDeTeste.conectar(instancia, UUID.randomUUID(), papel);
    }

    private static String tiquete(Duration login) {
        return ClienteDeTeste.tiquete(instancia, UUID.randomUUID(), "comprador", login);
    }
}
