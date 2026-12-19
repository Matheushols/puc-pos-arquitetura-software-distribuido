package br.pucminas.martelo.simulador;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import com.fasterxml.jackson.databind.JsonNode;

/** Section 11.5: thousands connected, two accepted bids per second, and the delay of each delivery. */
final class Carga {

    private static final int ENTRADAS_SIMULTANEAS = 60;
    private static final int META_P95_MS = 500;
    private static final int META_DA_VOLTA_MS = 5000;
    private static final int DURACAO_MAXIMA_DO_LOTE_S = 3600;
    private static final BigDecimal INCREMENTO = new BigDecimal("50.00");

    private final Configuracao configuracao;
    private final Cenario cenario;
    private final Relatorio relatorio = new Relatorio();
    private final List<ClienteVirtual> compradores = new ArrayList<>();
    private final List<ClienteVirtual> todos = new ArrayList<>();
    private final AtomicReference<BigDecimal> atual = new AtomicReference<>();
    private final CountDownLatch encerrado = new CountDownLatch(1);

    Carga(Configuracao configuracao) {
        this.configuracao = configuracao;
        this.cenario = new Cenario(configuracao);
    }

    boolean executar() throws InterruptedException {
        cenario.cadastrar("Carga do simulador", DURACAO_MAXIMA_DO_LOTE_S);
        for (int i = 1; i <= configuracao.usuariosDeCarga(); i++) {
            cenario.habilitar(usuario(i), "Uberaba/MG", "999999999999.00");
        }
        ClienteVirtual leiloeiro = cenario.cliente("leiloeiro", new Relatorio(), this::acompanhar);
        leiloeiro.conectar();
        conectarTodos();
        leiloeiro.comandar("ABRIR_LOTE", Cenario.LOTE);
        disputar();
        encerrar(leiloeiro);
        return conferir();
    }

    private void conectarTodos() throws InterruptedException {
        criar(configuracao.compradores(), compradores);
        todos.addAll(compradores);
        criar(configuracao.espectadores(), todos);
        long inicio = System.nanoTime();
        try (ExecutorService entradas = Executors.newFixedThreadPool(ENTRADAS_SIMULTANEAS)) {
            todos.forEach(cliente -> entradas.execute(cliente::conectar));
        }
        System.out.printf("%d conectados em %d ms, leilão %s%n", todos.size(), msDesde(inicio), cenario.leilao);
    }

    private void criar(int quantos, List<ClienteVirtual> destino) {
        for (int i = 0; i < quantos; i++) {
            destino.add(cenario.cliente(usuario(1 + i % configuracao.usuariosDeCarga()), relatorio, mensagem -> { }));
        }
    }

    private static String usuario(int numero) {
        return "carga-%02d".formatted(numero);
    }

    private void acompanhar(JsonNode mensagem) {
        switch (mensagem.path("tipo").asText()) {
            case "LOTE_ABERTO" -> atual.set(new BigDecimal(mensagem.at("/dados/lanceInicial").asText())
                    .subtract(INCREMENTO));
            case "LANCE_ACEITO" -> atual.set(new BigDecimal(mensagem.at("/dados/valor").asText()));
            case "LOTE_ENCERRADO" -> encerrado.countDown();
            default -> { }
        }
    }

    /** In each turn two buyers want the same value, as in section 16.4. */
    private void disputar() throws InterruptedException {
        long fim = System.nanoTime() + configuracao.duracao().toNanos();
        long proximoResumo = System.nanoTime();
        for (int turno = 0; System.nanoTime() < fim; turno++) {
            LockSupport.parkNanos(configuracao.intervaloEntreLances().toNanos());
            BigDecimal valor = atual.get();
            if (valor != null) {
                String proximo = valor.add(INCREMENTO).toPlainString();
                sortear().lancar(Cenario.LOTE, proximo, "t" + turno + "-a");
                sortear().lancar(Cenario.LOTE, proximo, "t" + turno + "-b");
            }
            if (System.nanoTime() > proximoResumo) {
                proximoResumo = System.nanoTime() + Duration.ofSeconds(5).toNanos();
                todos.forEach(ClienteVirtual::verificarSilencio);
                System.out.println(relatorio.resumo());
            }
        }
    }

    private ClienteVirtual sortear() {
        return compradores.get(ThreadLocalRandom.current().nextInt(compradores.size()));
    }

    private void encerrar(ClienteVirtual leiloeiro) throws InterruptedException {
        esperarTodosConectados();
        leiloeiro.comandar("ENCERRAR_LOTE", Cenario.LOTE);
        if (!encerrado.await(15, TimeUnit.SECONDS)) {
            System.out.println("o encerramento não chegou ao leiloeiro");
        }
        long limite = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        long ultima = ultimaSequencia();
        while (atrasados(ultima) > 0 && System.nanoTime() < limite) {
            Thread.sleep(100);
        }
        leiloeiro.terminar();
    }

    private void esperarTodosConectados() throws InterruptedException {
        long limite = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!todos.stream().allMatch(ClienteVirtual::conectado) && System.nanoTime() < limite) {
            Thread.sleep(100);
        }
    }

    private long ultimaSequencia() {
        return cenario.api.ler("/api/leiloes/" + cenario.leilao, "operador").at("/lotes/0/seq").asLong();
    }

    private long atrasados(long ultima) {
        return todos.stream().filter(cliente -> cliente.ultimas().getOrDefault(Cenario.LOTE, 0L) != ultima).count();
    }

    private boolean conferir() {
        long ultima = ultimaSequencia();
        long incompletos = atrasados(ultima);
        todos.forEach(ClienteVirtual::terminar);
        int p95 = relatorio.percentilDoAtraso(95);
        boolean aprovado = incompletos == 0 && relatorio.entregas() > 0 && p95 < META_P95_MS
                && relatorio.percentilDaVolta(95) <= META_DA_VOLTA_MS;
        System.out.println(relatorio.resumo());
        System.out.printf("RESULTADO %s: %d eventos no lote, %d de %d clientes com todos eles, p95=%d ms (meta %d)%n",
                aprovado ? "OK" : "FALHOU", ultima, todos.size() - incompletos, todos.size(), p95, META_P95_MS);
        return aprovado;
    }

    private static long msDesde(long inicio) {
        return Duration.ofNanos(System.nanoTime() - inicio).toMillis();
    }
}
