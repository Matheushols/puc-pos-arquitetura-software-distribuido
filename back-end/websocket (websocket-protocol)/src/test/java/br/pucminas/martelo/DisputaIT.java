package br.pucminas.martelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.martelo.aplicacao.EncerrarLotesVencidos;
import br.pucminas.martelo.aplicacao.EventoPublicado;
import br.pucminas.martelo.aplicacao.portas.CanalDeEventos;
import br.pucminas.martelo.aplicacao.portas.Eventos;
import br.pucminas.martelo.teste.ClienteDeTeste;
import br.pucminas.martelo.teste.InstanciaDeTeste;
import br.pucminas.martelo.teste.Pregao;
import br.pucminas.martelo.teste.RelogioDeTeste;

/** Order, concurrency and the hammer, with two instances over the same PostgreSQL and Redis (sections 9 and 11). */
class DisputaIT {

    private final InstanciaDeTeste um = InstanciaDeTeste.permanente(1);
    private final InstanciaDeTeste dois = InstanciaDeTeste.permanente(2);
    private final List<ClienteDeTeste> clientes = new ArrayList<>();

    @AfterEach
    void arrumar() {
        clientes.forEach(ClienteDeTeste::close);
        RelogioDeTeste.UNICO.soltar();
    }

    @Test
    void lanceChegaAosClientesDasDuasInstancias() {
        Pregao pregao = new Pregao(um).abrir();
        ClienteDeTeste antonio = conectar(pregao, um, "Antônio Ferreira");
        ClienteDeTeste beatriz = conectar(pregao, dois, "Beatriz Prado");

        antonio.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "a-1");

        JsonNode paraBeatriz = beatriz.proxima("LANCE_ACEITO");
        assertThat(paraBeatriz.path("seq").asLong()).isEqualTo(2);
        assertThat(paraBeatriz.at("/dados/valor").asText()).isEqualTo("2800.00");
        assertThat(paraBeatriz.at("/dados/comprador").asText()).isEqualTo("Antônio · Uberaba/MG");
        assertThat(paraBeatriz.toString()).doesNotContain("Ferreira", "idCliente", "a-1");
        assertThat(antonio.proxima("LANCE_ACEITO").at("/dados/idCliente").asText()).isEqualTo("a-1");
    }

    @Test
    void t09_cinquentaLancesIguaisAoMesmoTempo() throws InterruptedException {
        Pregao pregao = new Pregao(um).abrir();
        IntStream.range(0, 50).parallel().mapToObj(i -> pregao.conectar(i % 2 == 0 ? um : dois,
                pregao.comprador("Comprador" + i))).toList().forEach(clientes::add);

        aoMesmoTempo(cliente -> cliente.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "x-1"));

        clientes.forEach(cliente -> cliente.proxima("LANCE_ACEITO"));
        await().atMost(Duration.ofSeconds(10)).until(() -> recusas() == 49);
        assertThat(pregao.lances("la.resultado = 'ACEITO'")).isEqualTo(1);
        assertThat(pregao.lances("la.motivo_recusa = 'LANCE_DESATUALIZADO'")).isEqualTo(49);
        assertThat(pregao.eventos()).isEqualTo(2);
    }

    @Test
    void disputaAcirradaChegaIgualEEmOrdemParaTodos() throws InterruptedException {
        Pregao pregao = new Pregao(um).abrir();
        for (int i = 0; i < 8; i++) {
            conectar(pregao, i % 2 == 0 ? um : dois, "Comprador" + i);
        }
        int rodadas = 25;
        for (int rodada = 0; rodada < rodadas; rodada++) {
            String valor = 2800 + 50 * rodada + ".00";
            String id = "r-" + rodada;
            aoMesmoTempo(cliente -> cliente.lancar(pregao.leilao, Pregao.LOTE, valor, id));
            long seq = rodada + 2L;
            clientes.forEach(cliente -> cliente.comSeq(seq));
        }

        List<Long> esperadas = LongStream.rangeClosed(2, rodadas + 1).boxed().toList();
        assertThat(clientes).allSatisfy(cliente -> assertThat(cliente.sequencias()).isEqualTo(esperadas));
    }

    @Test
    void t10_mesmoIdClienteDuasVezes() {
        Pregao pregao = new Pregao(um).abrir();
        UUID usuario = pregao.comprador("Beatriz Prado");
        ClienteDeTeste antes = guardar(pregao.conectar(um, usuario));
        antes.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "b-41");
        antes.proxima("LANCE_ACEITO");

        ClienteDeTeste depois = guardar(pregao.conectar(dois, usuario));
        depois.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "b-41");

        JsonNode resposta = depois.proxima("LANCE_ACEITO");
        assertThat(resposta.path("seq").asLong()).isEqualTo(2);
        assertThat(resposta.at("/dados/recuperado").asBoolean()).isTrue();
        assertThat(resposta.at("/dados/idCliente").asText()).isEqualTo("b-41");
        assertThat(pregao.lances("true")).isEqualTo(1);
        assertThat(pregao.eventos()).isEqualTo(2);
    }

    @Test
    void mesmoIdClienteEmOutroLeilaoEhOutroLance() {
        Pregao sabado = new Pregao(um).abrir();
        UUID usuario = sabado.comprador("Antônio Ferreira");
        Pregao domingo = new Pregao(um).abrir();
        domingo.habilitar(usuario, "Antônio Ferreira", "Uberaba/MG", "10000000.00");
        for (Pregao pregao : List.of(sabado, domingo)) {
            ClienteDeTeste antonio = guardar(pregao.conectar(um, usuario));
            antonio.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "a-1");

            JsonNode aceito = antonio.proxima("LANCE_ACEITO");
            assertThat(aceito.path("leilao").asText()).isEqualTo(pregao.leilao);
            assertThat(aceito.at("/dados").has("recuperado")).isFalse();
        }
    }

    @Test
    void t17_soUmaInstanciaEncerraCadaLote() {
        List<Pregao> pregoes = IntStream.range(0, 6)
                .mapToObj(i -> new Pregao(um, Duration.ofMillis(700)).abrir()).toList();
        ClienteDeTeste cliente = guardar(ClienteDeTeste.conectar(dois, UUID.randomUUID(), "comprador")
                .entrar(pregoes.getFirst().leilao, java.util.Map.of(Pregao.LOTE, 0L)));

        assertThat(cliente.proxima("LOTE_ENCERRADO").at("/dados/resultado").asText()).isEqualTo("SEM_ARREMATE");
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(pregoes).allSatisfy(pregao -> {
            assertThat(pregao.status()).isEqualTo("SEM_ARREMATE");
            assertThat(pregao.eventos()).isEqualTo(2);
        }));
        assertThat(cliente.recebidas("LOTE_ENCERRADO")).hasSize(1);
    }

    @Test
    void t18_lanceUmMilissegundoAntesDaBuscaProrroga() {
        Instant abertura = Instant.parse("2027-03-13T23:30:00Z");
        RelogioDeTeste.UNICO.parar(abertura);
        Pregao pregao = new Pregao(um).abrir();
        ClienteDeTeste carlos = conectar(pregao, um, "Carlos Duarte");
        Instant fim = abertura.plusSeconds(120);

        RelogioDeTeste.UNICO.parar(fim.minusMillis(1));
        carlos.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "c-1");
        JsonNode aceito = carlos.proxima("LANCE_ACEITO");
        RelogioDeTeste.UNICO.parar(fim);
        um.bean(EncerrarLotesVencidos.class).executar();
        dois.bean(EncerrarLotesVencidos.class).executar();

        assertThat(aceito.at("/dados/prorrogado").asBoolean()).isTrue();
        assertThat(aceito.at("/dados/fimPrevisto").asText()).isEqualTo("2027-03-13T23:32:29.999Z");
        assertThat(pregao.status()).isEqualTo("ABERTO");
    }

    @Test
    void t19_lanceDepoisDoFim() {
        Pregao pregao = new Pregao(um, Duration.ofMillis(500)).abrir();
        ClienteDeTeste carlos = guardar(ClienteDeTeste.conectar(um, pregao.comprador("Carlos"), "comprador")
                .entrar(pregao.leilao));
        carlos.proxima("LOTE_ENCERRADO");

        carlos.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "c-1");

        assertThat(carlos.proxima("LANCE_RECUSADO").at("/dados/motivo").asText()).isEqualTo("LOTE_ENCERRADO");
    }

    @Test
    void eventoPerdidoNoRedisChegaPeloBanco() {
        Pregao pregao = new Pregao(um).abrir();
        ClienteDeTeste cliente = conectar(pregao, um, "Beatriz");

        pregao.registrarSemPublicar(2, 4);

        cliente.comSeq(4);
        assertThat(cliente.sequencias()).containsExactly(2L, 3L, 4L);
    }

    @Test
    void eventosTrocadosNoRedisSaemEmOrdem() {
        Pregao pregao = new Pregao(um).abrir();
        ClienteDeTeste cliente = conectar(pregao, um, "Beatriz");
        pregao.registrarSemPublicar(2, 3);
        var eventos = um.bean(Eventos.class).depoisDe(pregao.leilao, Pregao.LOTE, 1, 2);

        CanalDeEventos canal = dois.bean(CanalDeEventos.class);
        canal.publicar(new EventoPublicado(pregao.leilao, Pregao.LOTE, eventos.get(1)));
        canal.publicar(new EventoPublicado(pregao.leilao, Pregao.LOTE, eventos.get(0)));

        cliente.comSeq(3);
        assertThat(cliente.sequencias()).containsExactly(2L, 3L);
    }

    private long recusas() {
        return clientes.stream().mapToLong(cliente -> cliente.recebidas("LANCE_RECUSADO").size()).sum();
    }

    private void aoMesmoTempo(java.util.function.Consumer<ClienteDeTeste> acao) throws InterruptedException {
        CountDownLatch largada = new CountDownLatch(1);
        List<Thread> linhas = clientes.stream().map(cliente -> Thread.ofPlatform().start(() -> {
            try {
                largada.await();
                acao.accept(cliente);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        })).toList();
        largada.countDown();
        for (Thread linha : linhas) {
            linha.join();
        }
    }

    private ClienteDeTeste conectar(Pregao pregao, InstanciaDeTeste onde, String nome) {
        return guardar(pregao.conectar(onde, pregao.comprador(nome)));
    }

    private ClienteDeTeste guardar(ClienteDeTeste cliente) {
        clientes.add(cliente);
        return cliente;
    }
}
